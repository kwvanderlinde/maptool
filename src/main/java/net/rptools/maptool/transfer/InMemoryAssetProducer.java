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
import java.nio.ByteBuffer;
import javax.annotation.Nullable;
import net.rptools.lib.MD5Key;
import net.rptools.maptool.model.Asset;
import net.rptools.maptool.server.proto.AssetChunkDto;

public class InMemoryAssetProducer implements AssetProducer {
  private final AssetHeader header;
  private final ByteBuffer data;
  private final int chunkSize;
  private final AssetChunkDto.Builder chunkBuilder;

  public InMemoryAssetProducer(
      MD5Key id, String name, @Nullable Asset.Type type, byte[] data, int chunkSize) {
    this.header = new AssetHeader(id, name, type, data.length);
    this.data = ByteBuffer.wrap(data);
    this.chunkSize = chunkSize;
    this.chunkBuilder = AssetChunkDto.newBuilder().setId(id.toString());
  }

  @Override
  public void close() {
    /* Nothing to od */
  }

  @Override
  public AssetHeader getHeader() {
    return header;
  }

  @Override
  public AssetChunkDto nextChunk() {
    var size = Math.min(chunkSize, data.remaining());
    if (size == 0) {
      // Signal completion with zero size data.
      return chunkBuilder.setData(ByteString.EMPTY).build();
    }

    return chunkBuilder.setData(ByteString.copyFrom(data, size)).build();
  }
}
