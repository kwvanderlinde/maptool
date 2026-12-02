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
package net.rptools.maptool.model.library.addon;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.timeout;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

import net.rptools.maptool.client.script.javascript.JSScriptEngine;
import net.rptools.maptool.client.script.javascript.JSScriptEngine.ContextType;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Disabled;
import org.junit.jupiter.api.Test;

/**
 * What happens when an add-on library is initialized: its events run, and its JavaScript context is
 * set up.
 */
@Disabled
class AddOnLibraryInitTest {
  private static final String COUNT_FIRST =
      "var firstRuns = (typeof firstRuns === 'undefined' ? 0 : firstRuns) + 1;";
  private static final String COUNT_INIT =
      "var initRuns = (typeof initRuns === 'undefined' ? 0 : initRuns) + 1;";

  private AddOnTestLibrary.MapToolMocks mocks;
  private final java.util.List<AddOnTestLibrary> libraries = new java.util.ArrayList<>();
  private JSScriptEngine engine;

  @BeforeEach
  void setUp() {
    mocks = AddOnTestLibrary.mockMapTool(true);
    engine = JSScriptEngine.getInstance();
    engine.resetContexts();
  }

  @AfterEach
  void tearDown() {
    libraries.forEach(AddOnTestLibrary::close);
    engine.resetContexts();
    mocks.close();
  }

  private AddOnTestLibrary.Builder builder(String base) {
    return AddOnTestLibrary.builder(AddOnTestLibrary.uniqueNamespace(base));
  }

  private AddOnLibrary build(AddOnTestLibrary.Builder builder) {
    var lib = builder.build();
    libraries.add(lib);
    return lib.library();
  }

  private static String contextName(AddOnLibrary library) {
    return "addon:" + library.getNamespace();
  }

  private int number(AddOnLibrary library, ContextType type, String variable) {
    var context = engine.getContext(contextName(library), type);
    if (context.isEmpty()) {
      return -1;
    }

    var value = context.get().eval("typeof " + variable + " === 'undefined' ? 0 : " + variable);
    return value.asInt();
  }

  private boolean needsInit(AddOnLibrary library) throws Exception {
    return library.getLibraryData().needsInitialization().get();
  }

  @Test
  void firstInitRunsOnlyTheFirstTimeAndInitRunsEveryTime() throws Exception {
    var library =
        build(
            builder("events")
                .file("events/first.js", COUNT_FIRST)
                .file("events/init.js", COUNT_INIT)
                .event("onFirstInit", "events/first.js", "")
                .event("onInit", "events/init.js", ""));

    AddOnTestLibrary.await("First library init", library.initialize());
    assertEquals(1, number(library, ContextType.Regular, "initRuns"));
    assertEquals(1, number(library, ContextType.Regular, "firstRuns"));

    AddOnTestLibrary.await("Second library init", library.initialize());
    assertEquals(2, number(library, ContextType.Regular, "initRuns"));
    assertEquals(1, number(library, ContextType.Regular, "firstRuns"));
  }

  @Test
  void theAddOnIsMarkedInitializedAfterItsFirstInit() throws Exception {
    var library =
        build(
            builder("flag")
                .file("events/first.js", COUNT_FIRST)
                .event("onFirstInit", "events/first.js", ""));
    var future = assertDoesNotThrow(library::initialize);
    AddOnTestLibrary.await("Library init", future);

    assertFalse(needsInit(library), "the add-on must be initialized");
    assertEquals(1, number(library, ContextType.Regular, "firstRuns"));
  }

  @Test
  void aLeadingSlashInAnEventPathIsAccepted() {
    var library =
        build(
            builder("slash")
                .file("events/init.js", COUNT_INIT)
                .event("onInit", "/events/init.js", ""));

    AddOnTestLibrary.await("Library init", library.initialize());

    assertEquals(1, number(library, ContextType.Regular, "initRuns"));
  }

  @Test
  void anAddOnWithNoEventsInitializesCleanly() {
    var library = build(builder("noevents").file("public/a.js", "1;"));

    var future = assertDoesNotThrow(library::initialize);
    AddOnTestLibrary.await("Library init", future);

    assertTrue(
        engine.getContext(contextName(library), ContextType.AddOn).isPresent(),
        "the add-on's context must be available");
    assertTrue(
        engine.getContext(contextName(library), ContextType.Regular).isEmpty(),
        "the regular context must not be available");
  }

  @Test
  void mtScriptEventsAreRun() throws Exception {
    var library =
        build(
            builder("mts").event("onFirstInit", "", "firstMacro").event("onInit", "", "initMacro"));
    String ns = library.getNamespace();

    AddOnTestLibrary.await("Library init", library.initialize());

    verify(mocks.parser(), timeout(5000).times(1))
        .runMacro(any(), eq("firstMacro@lib:" + ns), eq(""), eq(true));
    verify(mocks.parser(), timeout(5000).times(1))
        .runMacro(any(), eq("initMacro@lib:" + ns), eq(""), eq(true));
  }

  @Test
  void mtScriptFirstInitIsNotRunAgainOnTheSecondInitialization() throws Exception {
    var library =
        build(
            builder("mts2")
                .event("onFirstInit", "", "firstMacro")
                .event("onInit", "", "initMacro"));
    String ns = library.getNamespace();

    AddOnTestLibrary.await("First library init", library.initialize());
    verify(mocks.parser(), timeout(5000).times(1))
        .runMacro(any(), eq("initMacro@lib:" + ns), eq(""), eq(true));
    AddOnTestLibrary.await("Second library init", library.initialize());

    verify(mocks.parser(), timeout(5000).times(2))
        .runMacro(any(), eq("initMacro@lib:" + ns), eq(""), eq(true));
    verify(mocks.parser(), times(1)).runMacro(any(), eq("firstMacro@lib:" + ns), eq(""), eq(true));
  }

  // Context handling

  @Test
  void eventsRunInARegularContextNotTheAddOnContext() {
    var library =
        build(
            builder("split")
                .file("events/init.js", COUNT_INIT)
                .event("onInit", "events/init.js", ""));

    AddOnTestLibrary.await("Library init", library.initialize());

    assertEquals(1, number(library, ContextType.Regular, "initRuns"));

    // The add-on context is created, but the event does not run in it.
    assertTrue(engine.getContext(contextName(library), ContextType.AddOn).isPresent());
    assertEquals(0, number(library, ContextType.AddOn, "initRuns"));
  }

  @Test
  void theRegularContextOfAnAddOnIsTrusted() {
    var library =
        build(
            builder("trust")
                .file("events/init.js", COUNT_INIT)
                .event("onInit", "events/init.js", ""));

    AddOnTestLibrary.await("Library init", library.initialize());

    assertEquals(1, number(library, ContextType.Regular, "initRuns"));
    assertTrue(
        engine.getContext(contextName(library), ContextType.Regular).orElseThrow().trusted());
    assertTrue(engine.getContext(contextName(library), ContextType.AddOn).orElseThrow().trusted());
  }

  @Test
  void initializingAgainReplacesTheAddOnContext() {
    var library = build(builder("replace").file("public/a.js", "1;"));

    AddOnTestLibrary.await("First library init", library.initialize());
    assertTrue(
        engine.getContext(contextName(library), ContextType.AddOn).isPresent(),
        "the add-on's context must be available");
    var first = engine.getContext(contextName(library), ContextType.AddOn).orElseThrow();
    first.eval("var leftover = 1;");

    AddOnTestLibrary.await("Second library init", library.initialize());
    assertTrue(
        engine.getContext(contextName(library), ContextType.AddOn).isPresent(),
        "the add-on's context must be available");
    var second = engine.getContext(contextName(library), ContextType.AddOn).orElseThrow();
    assertNotSame(first, second, "the add-on's context must be replaced");
    assertEquals("undefined", second.eval("typeof leftover").asString());
  }

  @Test
  void initializingAgainKeepsTheStateOfTheRegularContext() {
    var library =
        build(
            builder("keep")
                .file("events/init.js", COUNT_INIT)
                .event("onInit", "events/init.js", ""));

    AddOnTestLibrary.await("First library init", library.initialize());
    assertEquals(1, number(library, ContextType.Regular, "initRuns"));

    AddOnTestLibrary.await("Second library init", library.initialize());
    // The counter keeps counting, as the same context is reused; the unified AddOn context is
    // replaced instead, starting from nothing.
    assertEquals(2, number(library, ContextType.Regular, "initRuns"));
  }

  @Test
  void cleanupRemovesTheAddOnContext() {
    var library = build(builder("cleanup").file("public/a.js", "1;"));
    AddOnTestLibrary.await("Library init", library.initialize());
    assertTrue(
        engine.getContext(contextName(library), ContextType.AddOn).isPresent(),
        "the add-on's context must be available");

    library.cleanup();

    assertTrue(engine.getContext(contextName(library), ContextType.AddOn).isEmpty());
  }

  @Test
  void cleanupLeavesTheRegularContextBehind() {
    var library =
        build(
            builder("leak")
                .file("events/init.js", COUNT_INIT)
                .event("onInit", "events/init.js", ""));
    AddOnTestLibrary.await("Library init", library.initialize());
    assertEquals(1, number(library, ContextType.Regular, "initRuns"));

    library.cleanup();

    // The events ran in the Regular context, which cleanup does not know about.
    assertTrue(engine.getContext(contextName(library), ContextType.Regular).isPresent());
  }

  // Failures

  @Test
  void aMissingEventFileDoesNotMakeInitializeThrow() {
    var library = build(builder("missing").event("onInit", "events/nothing.js", ""));

    var future = assertDoesNotThrow(library::initialize);
    assertThrows(AssertionError.class, () -> AddOnTestLibrary.await("Library init", future));
  }

  @Test
  void aMissingFirstInitFileLeavesTheAddOnUninitialized() throws Exception {
    var library =
        build(
            builder("missingfirst")
                .file("events/init.js", COUNT_INIT)
                .event("onFirstInit", "events/nothing.js", "")
                .event("onInit", "events/init.js", ""));

    var future = assertDoesNotThrow(library::initialize);
    assertThrows(AssertionError.class, () -> AddOnTestLibrary.await("Library init", future));
    assertTrue(
        engine.getContext(contextName(library), ContextType.AddOn).isPresent(),
        "the add-on's context must be available");

    // The failure stops the rest of initialization: onInit does not run, and the add-on is not
    // marked as initialized, so onFirstInit is tried again next time.
    assertTrue(needsInit(library));
    assertEquals(0, number(library, ContextType.Regular, "initRuns"));
    verify(mocks.parser(), never()).runMacro(any(), any(), any(), eq(true));
  }

  @Test
  void aScriptErrorInAnEventDoesNotMakeInitializeThrow() {
    var library =
        build(
            builder("throws")
                .file("events/init.js", "throw new Error('boom');")
                .event("onInit", "events/init.js", ""));

    var future = assertDoesNotThrow(library::initialize);
    assertThrows(AssertionError.class, () -> AddOnTestLibrary.await("Library init", future));
  }
}
