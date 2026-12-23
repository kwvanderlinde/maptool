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

import com.google.protobuf.Empty;
import net.rptools.lib.MD5Key;
import net.rptools.maptool.model.Asset;
import net.rptools.maptool.server.proto.AssetChunkDto;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

/** An {@link AssetProducer} that always fails. */
public class FailingAssetProducer implements AssetProducer {
  private static final Logger log = LogManager.getLogger(FailingAssetProducer.class);

  private final AssetHeader header;

  public FailingAssetProducer(MD5Key id, String name) {
    this.header = new AssetHeader(id, name, 0, Asset.Type.INVALID);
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
    return AssetChunkDto.newBuilder()
        .setId(header.id().toString())
        .setFail(Empty.newBuilder())
        .build();
  }
}
