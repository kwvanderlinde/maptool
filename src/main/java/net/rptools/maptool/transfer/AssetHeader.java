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

import javax.annotation.Nullable;
import net.rptools.lib.MD5Key;
import net.rptools.maptool.model.Asset;
import net.rptools.maptool.server.proto.AssetTransferHeaderDto;

/**
 * Metadata to needed to track and interpret an asset transfer.
 *
 * @param id The asset hash
 * @param name The name of the asset, for display purposes
 * @param size The size of the asset stream in bytes.
 * @param type The type of the asset, or {@code null} if not known.
 */
public record AssetHeader(MD5Key id, String name, long size, @Nullable Asset.Type type) {

  public static AssetHeader fromDto(AssetTransferHeaderDto dto) {
    return new AssetHeader(
        new MD5Key(dto.getId()),
        dto.getName(),
        dto.getSize(),
        dto.hasType() ? Asset.Type.fromDto(dto.getType()) : null);
  }

  public AssetTransferHeaderDto toDto() {
    var builder =
        AssetTransferHeaderDto.newBuilder().setName(name).setId(id.toString()).setSize(size);
    if (type != null) {
      builder.setType(type.toDto());
    }
    return builder.build();
  }
}
