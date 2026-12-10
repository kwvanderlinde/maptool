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
package net.rptools.maptool.model;

import net.rptools.maptool.client.AppPreferences;

/** Creates {@link Grid} instances from a given {@link GridType}. */
public class GridFactory {
  public static Grid createGrid(GridType type) {
    return switch (type) {
      case Square -> new SquareGrid(AppPreferences.defaultGridSize.get(), 0, 0);
      case Isometric -> new IsometricGrid(AppPreferences.defaultGridSize.get(), 0, 0);
      case HexVertical -> new HexGridVertical(AppPreferences.defaultGridSize.get(), 1., 0, 0);
      case HexHorizontal -> new HexGridHorizontal(AppPreferences.defaultGridSize.get(), 1., 0, 0);
      case None -> new GridlessGrid(AppPreferences.defaultGridSize.get(), 0, 0);
    };
  }
}
