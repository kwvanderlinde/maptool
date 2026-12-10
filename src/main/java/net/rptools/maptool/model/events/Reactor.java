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
package net.rptools.maptool.model.events;

import io.reactivex.rxjava3.disposables.Disposable;
import io.reactivex.rxjava3.subjects.PublishSubject;
import io.reactivex.rxjava3.subjects.Subject;
import java.util.HashMap;
import java.util.Map;

public class Reactor<EventT> {
  private final Subject<EventT> subject = PublishSubject.create();
  private final Map<Reactor<?>, Disposable> subscriptions = new HashMap<>();

  public Reactor() {}

  public void post(EventT event) {
    subject.onNext(event);
  }

  public <T> void subscribe(Reactor<T> o, Handler<T, EventT> handler) {
    var disposable = o.subject.map(handler::handle).doOnNext(subject::onNext).subscribe();
    var old = subscriptions.put(o, disposable);
    if (old != null) {
      old.dispose();
    }
  }

  public void unsubscribe(Reactor<?> o) {
    var disposable = subscriptions.remove(o);
    if (disposable != null) {
      disposable.dispose();
    }
  }

  public interface Handler<InEventT, OutEventT> {
    OutEventT handle(InEventT incoming);
  }
}
