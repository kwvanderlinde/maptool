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
import net.rptools.maptool.server.proto.AssetChunkDto;

/**
 * Creates data chunks from binary data to transfer to clients.
 *
 * <p>The size of the chunk is determined by the implementation. If the data is small enough, it
 * might be represented as a single chunk, but will otherwise be represented as a sequence of
 * chunks.
 */
public interface AssetProducer extends AutoCloseable {
  void close();

  /**
   * @return the header needed to create the corresponding AssetConsumer
   */
  AssetHeader getHeader();

  /**
   * Get the next chunk of data.
   *
   * <p>There are three kinds of chunks:
   *
   * <ol>
   *   <li>Regular chunks, with their data set to a non-empty byte string.
   *   <li>Completion chunks, with their data set to an empty byte string.
   *   <li>Error chunks, with their data field not set.
   * </ol>
   *
   * <p>Completion chunks and error chunks indicate to clients that the server will stop
   * transferring data.
   *
   * <p>This method never blocks to wait for data.
   *
   * @return an {@link AssetChunkDto} with the next chunk of data, or {@code null} if no chunk is
   *     available.
   */
  @Nullable
  AssetChunkDto nextChunk();
}
