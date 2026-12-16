# Features by server role

Which features each plugin builds on each server role. A server with the role `all` builds every feature, except those
marked "not on all". A feature with no role ticked runs only on `all`. A feature with something under Needs is built
only where that plugin is installed.

The tables come from each feature's `@RunsOn` and `@PluginAdapter`. The plugins' role tests fail when this file is
out of date, and `./gradlew test -PupdateFeatureDocs` rewrites it.

<!-- shops -->
## Shops

| Feature | spawn | resource | camp | dungeon | event | Needs |
|---|:-:|:-:|:-:|:-:|:-:|---|
| AuctionHouseFeature | ✓ | ✓ | ✓ | ✓ | ✓ | |
| ShopkeeperNpcFeature | ✓ | ✓ | ✓ | ✓ | ✓ | Mapper, ModelEngine |
| ShopsFeature | ✓ | ✓ | ✓ | ✓ | ✓ | |
<!-- /shops -->

<!-- progression -->
## Progression

| Feature | spawn | resource | camp | dungeon | event | Needs |
|---|:-:|:-:|:-:|:-:|:-:|---|
| BoostersFeature | ✓ | ✓ | ✓ | ✓ | ✓ | |
| FishingFeature | ✓ | ✓ | ✓ | ✓ | ✓ | |
| FishingSkillsFeature | ✓ | ✓ | ✓ | ✓ | ✓ | |
| MiningFeature | ✓ | ✓ | ✓ | ✓ | ✓ | |
| MiningSkillsFeature | ✓ | ✓ | ✓ | ✓ | ✓ | |
| ProgressionFeature | ✓ | ✓ | ✓ | ✓ | ✓ | |
| WoodcuttingFeature | ✓ | ✓ | ✓ | ✓ | ✓ | |
| WoodcuttingSkillsFeature | ✓ | ✓ | ✓ | ✓ | ✓ | |
<!-- /progression -->

<!-- champions -->
## Champions

| Feature | spawn | resource | camp | dungeon | event | Needs |
|---|:-:|:-:|:-:|:-:|:-:|---|
| AchievementsFeature | ✓ | ✓ | ✓ | ✓ | ✓ | |
| AdminFeature | ✓ | ✓ | ✓ | ✓ | ✓ | |
| ArmorFeature | ✓ | ✓ | ✓ | ✓ | ✓ | |
| AugmentsFeature | ✓ | ✓ | ✓ | ✓ | ✓ | |
| BuildsFeature | ✓ | ✓ | ✓ | ✓ | ✓ | |
| CombatFeature | ✓ | ✓ | ✓ | ✓ | ✓ | |
| KatanaFeature | ✓ | ✓ | ✓ | ✓ | ✓ | ModelEngine |
| LegendsFeature | ✓ | ✓ | ✓ | ✓ | ✓ | |
| RolesFeature | ✓ | ✓ | ✓ | ✓ | ✓ | |
| SettingsFeature | ✓ | ✓ | ✓ | ✓ | ✓ | |
| SkillsFeature | ✓ | ✓ | ✓ | ✓ | ✓ | |
| StatsFeature | ✓ | ✓ | ✓ | ✓ | ✓ | |
| SuppliesFeature | ✓ | ✓ | ✓ | ✓ | ✓ | |
| TipsFeature | ✓ | ✓ | ✓ | ✓ | ✓ | |
| WeaponsFeature | ✓ | ✓ | ✓ | ✓ | ✓ | |
<!-- /champions -->

<!-- game -->
## Game

| Feature | spawn | resource | camp | dungeon | event | Needs |
|---|:-:|:-:|:-:|:-:|:-:|---|
| CommandsFeature | ✓ | ✓ | ✓ | ✓ | ✓ | |
| GameFlowFeature | ✓ | ✓ | ✓ | ✓ | ✓ | |
| LobbyFeature | ✓ | ✓ | ✓ | ✓ | ✓ | |
| PlayersFeature | ✓ | ✓ | ✓ | ✓ | ✓ | |
<!-- /game -->

<!-- clans -->
## Clans

| Feature | spawn | resource | camp | dungeon | event | Needs |
|---|:-:|:-:|:-:|:-:|:-:|---|
| BattleFatigueFeature | ✓ | ✓ | ✓ | ✓ | ✓ | |
| CampHallFeature | ✓ | ✓ | ✓ | ✓ | ✓ | |
| CampServerLimitFeature (not on all) |  |  | ✓ |  |  | |
| CampSettlersFeature | ✓ | ✓ | ✓ | ✓ | ✓ | |
| CampUpgradesFeature | ✓ | ✓ | ✓ | ✓ | ✓ | |
| CampsFeature | ✓ | ✓ | ✓ | ✓ | ✓ | |
| ChampionsRewardFeature | ✓ | ✓ | ✓ | ✓ | ✓ | |
| ClaimsFeature | ✓ | ✓ | ✓ | ✓ | ✓ | |
| ClanAuctionsFeature | ✓ | ✓ | ✓ | ✓ | ✓ | Shops |
| ClanBankFeature | ✓ | ✓ | ✓ | ✓ | ✓ | |
| ClanCommandsFeature | ✓ | ✓ | ✓ | ✓ | ✓ | |
| ClanCoreCrystalFeature | ✓ | ✓ | ✓ | ✓ | ✓ | |
| ClanDisplayFeature | ✓ | ✓ | ✓ | ✓ | ✓ | |
| ClanEnergyFeature | ✓ | ✓ | ✓ | ✓ | ✓ | |
| ClanFarmingFeature | ✓ | ✓ | ✓ | ✓ | ✓ | |
| ClanInsuranceFeature | ✓ | ✓ | ✓ | ✓ | ✓ | |
| ClanLeaderboardFeature | ✓ | ✓ | ✓ | ✓ | ✓ | |
| ClanLifecycleFeature | ✓ | ✓ | ✓ | ✓ | ✓ | |
| ClanMailboxFeature | ✓ | ✓ | ✓ | ✓ | ✓ | |
| ClanQuestsFeature | ✓ | ✓ | ✓ | ✓ | ✓ | |
| ClanTipsFeature | ✓ | ✓ | ✓ | ✓ | ✓ | |
| ClanTransportFeature | ✓ | ✓ | ✓ | ✓ | ✓ | |
| ClanWritingFeature | ✓ | ✓ | ✓ | ✓ | ✓ | |
| ClanZonesFeature | ✓ | ✓ | ✓ | ✓ | ✓ | |
| ClansAdminFeature | ✓ | ✓ | ✓ | ✓ | ✓ | |
| ClansCannonFeature | ✓ | ✓ | ✓ | ✓ | ✓ | ModelEngine |
| ClansChampionsFeature | ✓ | ✓ | ✓ | ✓ | ✓ | Champions |
| ClansCombatFeature | ✓ | ✓ | ✓ | ✓ | ✓ | |
| ClansItemsFeature | ✓ | ✓ | ✓ | ✓ | ✓ | |
| ClansSceneFeature | ✓ | ✓ | ✓ | ✓ | ✓ | Mapper, ModelEngine |
| ClansSettingsFeature | ✓ | ✓ | ✓ | ✓ | ✓ | |
| ClansWorldContentFeature | ✓ | ✓ | ✓ | ✓ | ✓ | Mapper |
| ExplosionFeature | ✓ | ✓ | ✓ | ✓ | ✓ | |
| MapFeature | ✓ | ✓ | ✓ | ✓ | ✓ | |
| MapIconsFeature | ✓ | ✓ | ✓ | ✓ | ✓ | Mapper |
| PersonalOreViewFeature | ✓ | ✓ | ✓ | ✓ | ✓ | packetevents |
| PillageFeature | ✓ | ✓ | ✓ | ✓ | ✓ | |
| ProgressionFeature | ✓ | ✓ | ✓ | ✓ | ✓ | Progression |
| ProtectionFeature | ✓ | ✓ | ✓ | ✓ | ✓ | |
| ResourceNodesFeature | ✓ | ✓ | ✓ | ✓ | ✓ | |
| SailingFeature | ✓ | ✓ | ✓ | ✓ | ✓ | |
| ShipsFeature | ✓ | ✓ | ✓ | ✓ | ✓ | |
| SpawnCannonFeature | ✓ | ✓ | ✓ | ✓ | ✓ | Mapper, ModelEngine |
| TerrainFeature | ✓ | ✓ | ✓ | ✓ | ✓ | |
| TrainingMineFeature | ✓ | ✓ | ✓ | ✓ | ✓ | |
| TravelHubOnJoinFeature |  |  |  |  |  | |
| TreeRespawnFeature | ✓ | ✓ | ✓ | ✓ | ✓ | |
| VoidWorldFeature | ✓ | ✓ | ✓ | ✓ | ✓ | |
| WhatsNewFeature | ✓ | ✓ | ✓ | ✓ | ✓ | |
| WorldRulesFeature | ✓ | ✓ | ✓ | ✓ | ✓ | |
<!-- /clans -->
