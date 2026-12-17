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
import java.io.FileInputStream;
import java.io.IOException;
import javax.annotation.Nullable;
import net.rptools.lib.MD5Key;
import net.rptools.maptool.model.Asset;
import net.rptools.maptool.server.proto.AssetChunkDto;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

/**
 * Creates data chunks for transferring binary data. Assumes large datasets (otherwise it would be a
 * direct transfer) so expects the data to be streamed from a file
 *
 * @author trevor
 */
public class AssetProducer {
  private static final Logger log = LogManager.getLogger(AssetProducer.class);
  private final AssetHeader header;
  private final File assetFile;
  private final byte[] buffer;
  private long currentPosition = 0;

  public AssetProducer(
      MD5Key id, String name, @Nullable Asset.Type type, File assetFile, int chunkSize) {
    if (assetFile == null || !assetFile.exists() || assetFile.isDirectory()) {
      throw new IllegalArgumentException(assetFile + " is an invalid asset path");
    }

    this.header = new AssetHeader(id, name, type, assetFile.length());
    this.assetFile = assetFile;
    this.buffer = new byte[chunkSize];
  }

  /**
   * @return the header needed to create the corresponding AssetConsumer
   */
  public AssetHeader getHeader() {
    return header;
  }

  /**
   * Get the next chunk of data
   *
   * @return an {@link AssetChunkDto} with the next chunk of data
   */
  public AssetChunkDto nextChunk() {
    var builder = AssetChunkDto.newBuilder().setId(header.id().toString());

    int bytesRead;
    try (FileInputStream in = new FileInputStream(assetFile)) {
      var bytesSkipped = in.skip(currentPosition);
      if (bytesSkipped < currentPosition) {
        throw new IOException(
            String.format(
                "Could not skip to the current position. Expected %d but only skipped %d",
                currentPosition, bytesSkipped));
      }
      bytesRead = in.read(buffer);
    } catch (IOException e) {
      log.error("Unexpected error while reading data for asset {}", header.id(), e);
      // Indicate the error by not setting any data.
      return builder.build();
    }
    if (bytesRead < 0) {
      // Indicate completion with zero size data.
      return builder.setData(ByteString.EMPTY).build();
    }
    currentPosition += bytesRead;

    return builder.setData(ByteString.copyFrom(buffer, 0, bytesRead)).build();
  }
}
