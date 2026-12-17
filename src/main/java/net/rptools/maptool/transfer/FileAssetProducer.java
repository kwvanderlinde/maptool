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
import java.io.ByteArrayInputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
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
 * @implNote Although this could be readily be generalized to operate on an arbitrary {@link
 *     InputStream}, we deliberately accept a {@link FileInputStream} so that it is not
 *     inadvertently used with a {@link ByteArrayInputStream} or similar. Although nothing bad would
 *     happen, there is the much more direct {@link InMemoryAssetProducer} for chunking in-memory
 *     assets.
 */
public class FileAssetProducer implements AssetProducer {
  private static final Logger log = LogManager.getLogger(FileAssetProducer.class);

  private final AssetHeader header;
  private final FileInputStream input;
  private final byte[] buffer;
  private boolean closed;

  public FileAssetProducer(
      MD5Key id, String name, @Nullable Asset.Type type, @Nonnull File file, int chunkSize)
      throws IOException {
    this.input = new FileInputStream(file);
    this.header = new AssetHeader(id, name, type, file.length());
    this.buffer = new byte[chunkSize];
  }

  /**
   * Closes the {@code FileAssetProducer}.
   *
   * <p>The underlying stream is also closed so that system resources can be released.
   */
  @Override
  public void close() {
    if (!closed) {
      closed = true;
      try {
        input.close();
      } catch (IOException e) {
        log.warn("Failed to close stream for asset {}", header.id(), e);
      }
    }
  }

  @Override
  public AssetHeader getHeader() {
    return header;
  }

  @Override
  public AssetChunkDto nextChunk() {
    var builder = AssetChunkDto.newBuilder().setId(header.id().toString());

    if (closed) {
      // This shouldn't happen. So return an error chunk by not setting any data.
      return builder.build();
    }

    int bytesRead;
    try {
      bytesRead = input.read(buffer);
    } catch (IOException e) {
      log.error("Unexpected error while reading data for asset {}", header.id(), e);
      // Indicate the error by not setting any data.
      return builder.build();
    }

    if (bytesRead < 0) {
      // Indicate completion with zero size data.
      return builder.setData(ByteString.EMPTY).build();
    }

    // A regular chunk with real data.
    return builder.setData(ByteString.copyFrom(buffer, 0, bytesRead)).build();
  }
}
