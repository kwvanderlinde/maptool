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
package net.rptools.maptool.server;

import java.util.LinkedList;
import java.util.List;
import javax.annotation.Nullable;
import net.rptools.maptool.server.proto.AssetChunkDto;
import net.rptools.maptool.transfer.AssetProducer;

public class AssetProducerManager {

  private final String connectionId;
  private final List<AssetProducer> producerList = new LinkedList<>();

  public AssetProducerManager(String connectionId) {
    this.connectionId = connectionId;
  }

  public String getConnectionId() {
    return connectionId;
  }

  /**
   * Add a new producer to the chunk queue. Assumes that the header has already been transferred to
   * the consumer. Producer chunks can then be retrieved via nextChunk()
   *
   * @param producer the new producer
   */
  public synchronized void addProducer(AssetProducer producer) {
    producerList.add(producer);
  }

  /**
   * Get the next chunk from the available producers
   *
   * @return an {@link AssetChunkDto} with the next size bytes of data
   */
  public synchronized @Nullable AssetChunkDto nextChunk() {
    if (producerList.isEmpty()) {
      return null;
    }

    AssetProducer producer = producerList.removeFirst();
    AssetChunkDto chunk = producer.nextChunk();
    if (!chunk.hasData() || chunk.getData().isEmpty()) {
      // Producer errored out or completed. Don't return it to the round-robin queue.
      producer.close();
    } else {
      // More chunks may remain, so queue it up again.
      producerList.addLast(producer);
    }
    return chunk;
  }
}
