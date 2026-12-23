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
import com.google.protobuf.Empty;
import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import javax.annotation.Nullable;
import net.rptools.lib.MD5Key;
import net.rptools.maptool.model.Asset;
import net.rptools.maptool.server.proto.AssetChunkDto;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

/**
 * An {@link AssetProducer} that reads from a file.
 *
 * @apiNote If your data is already in memory, look for {@link InMemoryAssetProducer} instead!
 */
public class FileAssetProducer implements AssetProducer {
  private static final Logger log = LogManager.getLogger(FileAssetProducer.class);

  private final AssetHeader header;
  private final FileInputStream input;
  private final byte[] buffer;

  public FileAssetProducer(
      MD5Key id, String name, File assetFile, @Nullable Asset.Type type, int chunkSize)
      throws IOException {
    this.header = new AssetHeader(id, name, assetFile.length(), type);
    this.input = new FileInputStream(assetFile);
    this.buffer = new byte[chunkSize];
  }

  @Override
  public void close() {
    try {
      this.input.close();
    } catch (IOException e) {
      log.error("Failed to close input stream for asset {}", header.id());
    }
  }

  @Override
  public AssetHeader getHeader() {
    return header;
  }

  @Override
  public AssetChunkDto nextChunk() {
    int bytesRead;
    try {
      bytesRead = input.read(buffer);
    } catch (IOException e) {
      log.error("Error while reading chunk for asset {}", header.id(), e);
      return AssetChunkDto.newBuilder()
          .setId(header.id().toString())
          .setFail(Empty.newBuilder())
          .build();
    }

    if (bytesRead < 0) {
      // EOF
      return AssetChunkDto.newBuilder()
          .setId(header.id().toString())
          .setComplete(Empty.newBuilder())
          .build();
    }

    return AssetChunkDto.newBuilder()
        .setId(header.id().toString())
        .setUpdate(ByteString.copyFrom(buffer, 0, bytesRead))
        .build();
  }
}
