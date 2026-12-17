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
package net.rptools.maptool.client;

import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CopyOnWriteArrayList;
import net.rptools.lib.MD5Key;
import net.rptools.maptool.server.proto.AssetChunkDto;
import net.rptools.maptool.transfer.AssetConsumer;
import net.rptools.maptool.transfer.ConsumerListener;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

public class AssetConsumerManager {
  private static final Logger log = LogManager.getLogger(AssetConsumerManager.class);
  private final Map<MD5Key, AssetConsumer> consumerMap = new HashMap<>();
  private final List<ConsumerListener> consumerListenerList = new CopyOnWriteArrayList<>();

  public AssetConsumerManager() {}

  /** Clear out all existing consumers and producers */
  public synchronized void flush() {
    consumerMap.clear();
  }

  /**
   * Add the corresponding consumer that is expecting to receive chunks. Add a ConsumerListener to
   * know when the asset is complete
   *
   * @param consumer the consumer which will receive the chunks
   */
  public synchronized void addConsumer(AssetConsumer consumer) {
    if (consumerMap.get(consumer.getId()) != null) {
      throw new IllegalArgumentException("Asset is already being downloaded: " + consumer.getId());
    }
    consumerMap.put(consumer.getId(), consumer);
    for (ConsumerListener listener : consumerListenerList) {
      listener.assetAdded(consumer.getId());
    }
  }

  /**
   * Update the appropriate asset. To be notified when the asset is complete add a ConsumerListener.
   * When the asset is complete it will be removed from the internal map automatically
   *
   * @param chunk the chunk to with the data of the update
   */
  public synchronized void update(AssetChunkDto chunk) {
    AssetConsumer consumer = consumerMap.get(new MD5Key(chunk.getId()));
    if (consumer == null) {
      // No harm, no foul.
      return;
    }

    /*
     * Three possibilities:
     * 1. A regular chunk that is just providing more data.
     * 2. A completion chunk that indicates no more data is expected.
     * 3. A failure chunk that indicates the server cannot provide necessary data.
     */

    if (!chunk.hasData()) {
      // Failure.
      consumerMap.remove(consumer.getId());
      for (ConsumerListener listener : consumerListenerList) {
        listener.assetFailed(consumer.getId());
      }
      // Now that everyone has been notified, remove the temp file
      consumer.getFilename().delete();
    } else if (chunk.getData().isEmpty()) {
      // Completion.
      consumerMap.remove(consumer.getId());
      for (ConsumerListener listener : consumerListenerList) {
        listener.assetComplete(consumer.getId(), consumer.getHeader(), consumer.getFilename());
      }
      // Now that everyone has been notified, remove the temp file
      consumer.getFilename().delete();
    } else {
      // Regular chunk.
      try {
        consumer.update(chunk.getData().toByteArray());
        for (ConsumerListener listener : consumerListenerList) {
          listener.assetUpdated(consumer.getId());
        }
      } catch (IOException e) {
        log.error("Failed to incorporate chunk for asset {}", consumer.getHeader().id(), e);
        // The consumer will be missing data, or the provide data doesn't make sense. So this asset
        // cannot be rescued.
        consumerMap.remove(consumer.getId());
        for (ConsumerListener listener : consumerListenerList) {
          listener.assetFailed(consumer.getId());
        }
      }
    }
  }

  /**
   * Get a list of current asset consumers, this is a good way to know what's going on in the system
   *
   * @return a list of consumers for the asset
   */
  public synchronized List<AssetConsumer> getAssetConsumers() {
    return new ArrayList<>(consumerMap.values());
  }

  public void addConsumerListener(ConsumerListener listener) {
    consumerListenerList.add(listener);
  }

  public void removeConsumerListener(ConsumerListener listener) {
    consumerListenerList.remove(listener);
  }
}
