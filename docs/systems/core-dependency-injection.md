# Dependency injection: Dagger components and features

Core and every plugin build their objects with Dagger. Guice isn't on a server's classpath (`NoGuiceTest`). The only
Guice left is the Velocity proxy entry points, because Velocity injects them itself.

## Components

Each plugin has one Dagger component, built once in `onEnable`.

| Plugin | Component | Depends on |
|---|---|---|
| Core | `CoreComponent` | nothing: it is the root |
| Shops, Progression, Champions, Game, Clans and the private plugins | `<Plugin>Component` | `CoreServices` |

`CoreComponent` extends `CoreServices`, so the object core builds is the one every plugin gets from
`core.getServices()`. A plugin's component takes it as a dependency:

```java
@Singleton
@Component(dependencies = CoreServices.class, modules = ShopsModule.class)
public interface ShopsComponent {
    Map<Class<?>, Provider<Feature>> features();

    @Component.Factory
    interface Factory {
        ShopsComponent create(@BindsInstance Shops plugin, CoreServices core);
    }
}
```

A plugin's `onEnable` builds the component and hands its features to `BPvPPlugin.enableFeatures`, which builds a
`CommandLoader` and a `FeatureRegistry` for it. `onDisable` calls `disableFeatures()`, and `reloadCommands()` re-reads
the commands' config:

```java
final CoreServices services = core.getServices();
component = DaggerShopsComponent.factory().create(this, services);
enableFeatures(services, component.features());
```

What other plugins may use from a plugin is its `<Plugin>Services` interface (`ShopsServices`, `ChampionsServices`,
`ProgressionServices`), which its component extends. Dagger won't let one singleton component depend on another, so a
plugin's main class passes the others' services into its own component's factory. Clans takes each as an `Optional`,
since those plugins may not be installed, and `LinkedPluginsModule` `@Provides` the services from them. Only features
`@PluginAdapter` gates on that plugin ask for them.

Nothing outside a plugin's main class reads a component (`getPlugin(X.class).getComponent()`, `x.getComponent().foo()`):
`./gradlew diAllowlist` fails on it. Inject the service instead, or have the code that creates the object pass it in.


## CoreServices: what a plugin can get from core

`CoreServices` lists the core services a plugin component may inject, in alphabetical order. A plugin can only inject
what it names. To offer one more, add it to `CoreServices`. Core's component already builds it.

`CoreComponent` extends only `CoreServices`. Its own extra methods are core's feature map and the few services `Core`
starts and stops itself, and `CoreServicesSurfaceTest` fails on any that `Core` doesn't call.

## Features

A feature is one piece of a plugin that is switched on or off as a unit. It extends `BaseFeature`, and its injected
constructor takes everything it registers and hands it over, so the constructor reads as a manifest:

- `listen(...)` for listeners and `command(...)` for commands, with their sub-commands wired as constructor parameters
  of the parent
- `tick(...)` for objects with `@UpdateEvent` methods that aren't listeners
- `reload(...)` for reloadables, reloaded once on enable and again on each plugin reload
- `provide()` for content: items, smart blocks, leaderboards, tips, achievement categories, achievements and
  achievement loaders
- `enable()` and `disable()` for anything else

Each plugin's module binds its features into a map:

```java
@Binds @IntoMap @ClassKey(SalvageFeature.class)
Feature salvage(SalvageFeature feature);
```

A feature that runs everywhere has no `@RunsOn` at all. `@RunsOn(ServerRole.ALL)` only widens a class inside a narrower
package, and the roles tests reject a list of every role. `onAll = false` keeps a feature off the all-in-one `all`
server, and `@RunsOn({})` puts it only there.

Core's features are split by lane across `Core{Item,World,System}Features`, which `CoreFeaturesModule` includes.

### Sub-commands

A small, fixed set is constructor parameters of the parent command. A large or open-ended set, such as `/clan`'s, goes
in a module with one `@Binds @IntoSet` per sub-command. The parent sorts the set by name once in its constructor. A
test asserts that every sub-command class is bound exactly once.

### Content sets

Skills, items and other content a plugin has many of are bound one per line into a Dagger set, the way features go
into the map. Adding one is a class plus one line:

```java
@Binds @IntoSet Skill agility(Agility skill);                  // RangerSkillsModule
@Binds @IntoSet @CoreItems BaseItem aetherCore(AetherCore item); // ItemsModule
```

- Champions' skills go in the role's `<Role>SkillsModule`, globals in `GlobalSkillsModule` and traits in
  `TraitSkillsModule`. `ChampionsModule` includes them, and `ChampionsSkills` takes the whole `Set<Skill>`.
  `@Deprecated` skills are left out.
- Items (`ItemsModule`, Champions' `ArmorModule`), achievements and their categories and loaders
  (`AchievementsModule`), socketables (`SocketablesModule`), profession nodes (`ProfessionNodesModule`) and tips
  (`ChampionsTipsModule`, `ClanTipsModule`) work the same way.
- A qualifier (`@CoreItems`, `@RoleArmor`) keeps each set apart, so one feature can't add to another's by accident.
- Dagger doesn't promise a set's order. Anything a player sees as a list sorts explicitly.
- Guards: `ItemsModuleTest` and its siblings compare the classes in a package with the module's `@Binds` methods.
  `FeatureChecks.modulesNotInstalled(<Component>)` fails when a module is never included, since its bindings would
  compile but never load.

`FeatureRegistry.enable` does this in order:

1. It builds only the features this server allows: `@RunsOn` (the server role) and `@PluginAdapter` (an optional
   plugin such as ModelEngine or PacketEvents) on the feature class decide.
2. It registers every feature's content before any feature's listeners or `enable()` run, so one feature's
   `enable()` can use another's items.
3. It registers listeners (with Bukkit and the `UpdateEventExecutor`), tickers, commands and reloadables, reloading
   each reloadable once, then calls `enable()` on each feature.

Nothing else registers listeners or updaters, and nothing scans the classpath. Work a service does once it is built,
such as subscribing to a bus topic, adding a packet listener or registering a scene factory, goes in a `start()` and
`stop()` pair on the service, called from the owning feature's `enable()` and `disable()`. Loading data at startup is a
reloadable.

`docs/features-by-role.md` in the repository lists where each plugin feature runs. After changing `@RunsOn` or
`@PluginAdapter`, rewrite it with `./gradlew test -PupdateFeatureDocs`.

Tests guard the wiring. Every plugin has the first two, built on core's test fixtures
(`testImplementation(testFixtures(project(":core")))`). Shops' tests are the example:

- `FeatureChecks.unboundHandlers(<package>)` lists listeners and commands no feature registers.
- `featuresPerRole(featuresIn(<Plugin>Module.class))` is compared with a table of which features run on each role.
- In core, `CoreFeatureBindingTest` fails when a class implementing `Feature` isn't bound in any of core's feature modules.

## Assisted injection

Assisted injection is for a class that needs services and also values only known when it is built, such as a skill
override built for an augment tier from the behaviour it rewrites. Mark its constructor `@AssistedInject` and those
values `@Assisted` (`@Assisted("name")` when two share a type), give it a nested `@AssistedFactory interface Factory`,
and inject the factory instead of the services. A class built only from such values keeps a plain constructor. Tests can
pass a lambda as the factory.

## Typed config

New config is a Lombok `@Value` class per feature with a static `read(ExtendedYamlConfiguration)`. It reads each value
with `getOrSave`, so missing defaults get written to the file. A module provides it:

```java
@Provides @Singleton
static TypedConfig<FishingConfig> fishingConfig(Progression plugin) {
    return TypedConfig.of(plugin, FishingConfig::read);
}
```

`TypedConfig.of(plugin, X::read)` reads `config.yml`; the overload with a file name reads another. A read writes the
file back only when it filled in a missing default. Read numbers with `getOrSaveInt` and `getOrSaveDouble`.

Callers hold the `TypedConfig` and call `get()` each time, so a reload takes effect.

## The duplicate-copy trap

Dagger builds any class with an `@Inject` constructor on demand. Nothing fails when two components build the same
class, so a stateful service can silently exist twice. Each copy has its own caches and listeners, and the bug only
shows in play.

- **A plugin component building a core service:** a plugin component injects a core class that `CoreServices` doesn't
  list. Dagger doesn't fail, because the class has an `@Inject` constructor: it builds a private copy inside the
  plugin's component. Check that every core type a plugin injects is in `CoreServices`.
- **A feature building a class it doesn't hand over:** a listener or command a feature constructs but doesn't pass to
  `listen(...)` or `command(...)` never registers. `FeatureChecks.unboundHandlers` catches the listeners and commands.

## Enforcement

`./gradlew diAllowlist` runs in CI. It fails on any `com.google.inject` or `org.reflections` import, `getInjector()`
call or service-locator lookup (`getPlugin(X.class).getServices()`, a static field set from `getServices()`, or a
component read outside its main class) in a main source not listed in `di-allowlist`, and on a plugin looked up with
`getPlugin(X.class)` outside its main class unless `plugin-lookup-allowlist` lists it. Both lists only shrink.
`di-allowlist` holds only the proxy's Velocity entry point, which stays for good.
