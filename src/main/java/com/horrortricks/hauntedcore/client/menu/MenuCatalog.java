package com.horrortricks.hauntedcore.client.menu;

import java.util.List;
import java.util.Set;
import org.jetbrains.annotations.Nullable;

/** The few settings of each horror mod that are worth a line of their own. Everything else is behind "All settings". */
final class MenuCatalog {
   static final String CORE = "hauntedcore";
   static final String CRAWLER = "crookedcrawler";

   static final List<Entry> MODS = List.of(
      new Entry(CORE, "Haunted Core", "masterEnabled", List.of(
         line(Kind.PRESETS, "presets"),
         line(Kind.PERCENT, "often", "globalIntensity").range(0.0, 2.0),
         line(Kind.NAMES, "names", "customFakeNames"),
         line(Kind.TOGGLE, "only_names", "useOnlyCustomFakeNames")
      )),
      new Entry("phantomjoin", "Uninvited", "enabled", List.of(
         line(Kind.TEXT, "guest_name", "guestName"),
         line(Kind.EVERY, "visitor", "minIntervalTicks", "maxIntervalTicks"),
         line(Kind.TOGGLE, "guest", "guestEnabled"),
         line(Kind.CHANCE, "death", "fakeDeathChance"),
         line(Kind.TOGGLE, "traces", "tracesEnabled"),
         line(Kind.TOGGLE, "tab", "showInTabList")
      )),
      new Entry("horrorchatmessages", "Haunted Chat", "enabled", List.of(
         line(Kind.EVERY, "message", "minIntervalTicks", "maxIntervalTicks"),
         line(Kind.CHANCE, "reply", "ghostReplyChance"),
         line(Kind.TOGGLE, "mood", "moodEnabled"),
         line(Kind.TOGGLE, "knows", "knowsYouEnabled"),
         line(Kind.TOGGLE, "words", "yourWordsEnabled")
      )),
      new Entry("horroractionbar", "Haunted Note", "enabled", List.of(
         line(Kind.EVERY, "note", "minIntervalTicks", "maxIntervalTicks"),
         line(Kind.TOGGLE, "chests", "chestNotesEnabled"),
         line(Kind.TOGGLE, "story", "noteStoryEnabled"),
         line(Kind.TOGGLE, "camp", "abandonedCampEnabled"),
         line(Kind.TOGGLE, "respawn", "respawnTriggerEnabled")
      )),
      new Entry("misplacedambience", "Haunted Sounds", "enabled", List.of(
         line(Kind.EVERY, "sound", "minIntervalTicks", "maxIntervalTicks"),
         line(Kind.PERCENT, "volume", "volume").range(0.0, 2.0),
         line(Kind.TOGGLE, "muffled", "wallMufflingEnabled"),
         line(Kind.TOGGLE, "open_air", "enableOpenAirFallback")
      )),
      new Entry("phantomsteps", "Someone's There", "enabled", List.of(
         line(Kind.EVERY, "steps", "minIntervalTicks", "maxIntervalTicks"),
         line(Kind.PERCENT, "volume", "volume").range(0.0, 2.0),
         line(Kind.TOGGLE, "stop", "stopWhenPlayerTurns"),
         line(Kind.TOGGLE, "one_too_many", "oneStepTooMany"),
         line(Kind.TOGGLE, "footprints", "footprints")
      )),
      new Entry("peripheralfigure", "He's Watching", "enabled", List.of(
         line(Kind.RATE, "often", "spawn_chance_per_tick"),
         line(Kind.TOGGLE, "window", "window_watcher_enabled"),
         line(Kind.TOGGLE, "behind", "behind_you_enabled"),
         line(Kind.TOGGLE, "face", "your_face_enabled"),
         line(Kind.TOGGLE, "lightning", "lightning_silhouette_enabled")
      )),
      new Entry("fakeachievementtoast", "Congratulations?", "enabled", List.of(
         line(Kind.EVERY, "message", "minIntervalTicks", "maxIntervalTicks"),
         line(Kind.TOGGLE, "series", "advancementSeries"),
         line(Kind.TOGGLE, "predictions", "predictions"),
         line(Kind.TOGGLE, "black_page", "blackPage"),
         line(Kind.TOGGLE, "finale", "finaleEffects")
      )),
      new Entry(CRAWLER, "Crooked Crawler", null, List.of(
         line(Kind.DAYS, "days", "directorDaysToFullHunt").range(1.0, 15.0),
         line(Kind.TOGGLE, "holes", "enableHoles"),
         line(Kind.TOGGLE, "path", "enablePathScenes"),
         line(Kind.NUMBER, "health", "maxHealth").range(20.0, 120.0),
         line(Kind.TOGGLE, "distant", "enableDistantHorrorAudio"),
         line(Kind.TOGGLE, "blood", "enableBlood")
      ))
   );

   /** Kept with the settings of the server, but every player's own game looks at it as well. */
   static final Set<String> YOURS_ANYWHERE = Set.of("behind_you_enabled");

   private MenuCatalog() {
   }

   private static Line line(Kind kind, String label, String... settings) {
      return new Line(kind, label, List.of(settings), 0.0, 1.0);
   }

   enum Kind {
      TOGGLE,
      /** Shortest and longest pause, both moved by one slider. */
      EVERY,
      /** How often, compared to the default. */
      RATE,
      CHANCE,
      PERCENT,
      DAYS,
      NUMBER,
      TEXT,
      NAMES,
      PRESETS
   }

   /** @param off the setting that switches the whole mod off, or null if it has none */
   record Entry(String modId, String name, @Nullable String off, List<Line> lines) {
   }

   /** @param settings names in the config file, without the sections around them */
   record Line(Kind kind, String label, List<String> settings, double from, double to) {
      Line range(double from, double to) {
         return new Line(this.kind, this.label, this.settings, from, to);
      }
   }
}
