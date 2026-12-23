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
import java.nio.ByteBuffer;
import net.rptools.lib.MD5Key;
import net.rptools.maptool.model.Asset;
import net.rptools.maptool.server.proto.AssetChunkDto;

/**
 * An {@link AssetProducer} that streams data from a {@code byte[]}.
 *
 * <p>This producer never creates a failure chunk.
 */
public class InMemoryAssetProducer implements AssetProducer {
  private final AssetHeader header;
  private final ByteBuffer data;
  private final int chunkSize;

  public InMemoryAssetProducer(
      MD5Key id, String name, byte[] data, Asset.Type type, int chunkSize) {
    this.header = new AssetHeader(id, name, data.length, type);
    this.data = ByteBuffer.wrap(data);
    this.chunkSize = chunkSize;
  }

  @Override
  public void close() {
    /* Nothing to do. */
  }

  @Override
  public AssetHeader getHeader() {
    return header;
  }

  @Override
  public AssetChunkDto nextChunk() {
    var size = Math.min(chunkSize, data.remaining());
    if (size == 0) {
      // Nothing left, so send a completion chunk.
      return AssetChunkDto.newBuilder()
          .setId(header.id().toString())
          .setComplete(Empty.newBuilder())
          .build();
    }

    return AssetChunkDto.newBuilder()
        .setId(header.id().toString())
        .setUpdate(ByteString.copyFrom(data, size))
        .build();
  }
}
