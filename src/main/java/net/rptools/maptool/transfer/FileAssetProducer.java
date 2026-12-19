/*
 * This software Copyright by the RPTools.net development team, and
 * licensed under the Affero GPL Version 3 or, at your option, any later
 * version.
 *
 * MapTool Source Code is distributed in the hope that it will be
 * useful, but WITHOUT ANY WARRANTY; without even the implied warranty
 * of MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.
 *
 * You should have received a copy of the GNU Affero General Public
 * License * along with this source Code.  If not, please visit
 * <https://www.gnu.org/licenses/> and specifically the Affero license
 * text at <https://www.gnu.org/licenses/agpl.html>.
 */
package net.rptools.maptool.transfer;

import com.google.protobuf.ByteString;
import java.io.File;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.channels.ClosedByInterruptException;
import java.nio.channels.FileChannel;
import java.nio.file.StandardOpenOption;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.atomic.AtomicBoolean;
import javax.annotation.Nonnull;
import javax.annotation.Nullable;
import net.rptools.lib.MD5Key;
import net.rptools.maptool.model.Asset;
import net.rptools.maptool.server.proto.AssetChunkDto;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

/**
 * An {@link AssetProducer} that reads from a file.
 *
 * @apiNote If your data is already in memory, look for {@link InMemoryAssetProducer}!
 */
public class FileAssetProducer implements AssetProducer {
  private static final Logger log = LogManager.getLogger(FileAssetProducer.class);

  private final AssetHeader header;
  private final ArrayBlockingQueue<AssetChunkDto> queue;
  private final AtomicBoolean stop;
  private final Thread thread;

  public FileAssetProducer(
      MD5Key id, String name, @Nullable Asset.Type type, @Nonnull File file, int chunkSize)
      throws IOException {
    var input = FileChannel.open(file.toPath(), StandardOpenOption.READ);

    this.header = new AssetHeader(id, name, type, file.length());
    // We really don't need a large capacity since other producers will get a turn while we fill up
    // our queue.
    this.queue = new ArrayBlockingQueue<>(5);
    this.stop = new AtomicBoolean(false);
    this.thread =
        Thread.ofVirtual()
            .name(String.format("AssetProducer-%s", id))
            .start(new ChunkingTask(input, chunkSize));
  }

  /**
   * Closes the {@code FileAssetProducer}.
   *
   * <p>The underlying stream is also closed so that system resources can be released.
   */
  @Override
  public void close() {
    this.stop.compareAndSet(false, true);
    // We could join on the thread as well to make sure it finishes, but there's really no point.
    // Interrupting it at least allows any blocking operations to quit.
    this.thread.interrupt();
  }

  @Override
  public AssetHeader getHeader() {
    return header;
  }

  @Override
  public AssetChunkDto nextChunk() {
    return this.queue.poll();
  }

  /**
   * Chunks the input file, pushing each chunk on {@link #queue}.
   *
   * <p>This thread will block if it is running far ahead of the reader of {@link #nextChunk()}
   * since the queue will fill up.
   */
  private final class ChunkingTask implements Runnable {
    private final FileChannel input;
    private final int chunkSize;

    public ChunkingTask(FileChannel input, int chunkSize) {
      this.input = input;
      this.chunkSize = chunkSize;
    }

    @Override
    public void run() {
      var buffer = ByteBuffer.allocate(chunkSize);
      try (var in = input) {
        var builder = AssetChunkDto.newBuilder().setId(header.id().toString());
        while (!stop.get()) {
          buffer.clear();
          int bytesRead;
          try {
            bytesRead = in.read(buffer); // Blocks, but is interruptible.
          } catch (ClosedByInterruptException e) {
            // Thread was interrupted while we were reading, i.e., AssetProducer was closed. This is
            // not a transfer error, so don't produce an asset chunk. Just clean up.
            return;
          } catch (IOException e) {
            log.error("Unexpected error while reading data for asset {}", header.id(), e);
            // Indicate the error by not setting any data.
            enqueue(builder.clearData().build());
            return;
          }
          buffer.flip();

          if (bytesRead == 0) {
            // Nothing was read, but there's also no error.
            continue;
          } else if (bytesRead < 0) {
            // EOF. Indicate completion with zero size data.
            enqueue(builder.setData(ByteString.EMPTY).build());
            return;
          } else {
            enqueue(builder.setData(ByteString.copyFrom(buffer)).build());
          }
        }
      } catch (IOException e) {
        log.warn("Failed to close stream for asset {}", header.id(), e);
      }
    }

    private void enqueue(AssetChunkDto message) {
      try {
        queue.put(message);
      } catch (InterruptedException e) {
        log.info("Interrupted while trying to enqueue the next message.");
        // The thread will quit the next time through its loop.
        stop.set(true);
      }
    }
  }
}
