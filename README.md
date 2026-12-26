Repository containing all of BetterPvP's plugins and services. [AGENTS.md](AGENTS.md) covers the build and how to work here.

## Dependencies:
- [Java 25](https://www.oracle.com/java/technologies/downloads/#java25)
- [PaperSpigot](https://papermc.io/downloads)
- [Docker](https://www.docker.com/) or for Windows and Mac users [Docker Desktop](https://www.docker.com/products/docker-desktop)
- [LibsDisguises](https://www.spigotmc.org/resources/libs-disguises.32453)
- [Mapper](https://github.com/BetterPvP/Mapper)
- [ProtocolLib](https://www.spigotmc.org/resources/protocollib.1997/) (required for some plugins)
- [Nexo](https://www.spigotmc.org/resources/nexo.123456/) (soft, used by: Clans)
- [MythicMobs](https://www.spigotmc.org/resources/mythicmobs.5702/) (soft, used by: Clans)
- [Golem](https://github.com/BetterPvP/Golem) (soft, used by: Core, Clans, Shops)
- [ModelEngine](https://www.spigotmc.org/resources/modelengine.79477/) (soft, used by: Core, Champions)

- A Postgres server ([Bundled](docker))
## Development Setup
1. Clone this repository and open it with your IDE of choice:
    ```bash
    git clone https://github.com/Mykindos/BetterPvP.git
    ```
    Then run `git switch camps/main`. Work happens there until the camps update merges into `master`, the branch a clone starts on.
2. Create your Postgres server. If you have Docker installed, you can use the bundled `docker-compose.yml` file to create both servers by running the `setup.sh` script in the `docker` folder
3. Compiling needs no login. The API of our model plugin, Golem, comes from `https://repo.brauw.dev/releases`. To try a change to Golem, run `./gradlew publishToMavenLocal -Pversion=<version>` in a clone of it, with the version of `golem-api` in `settings.gradle.kts`. Gradle looks in the local Maven folder first.

    Core, Clans and Shops only show models on a server that has the Golem plugin. Its jar is in a private GitHub package: `docker/server/plugins.json` holds the address, and downloading it takes a classic GitHub token with `read:packages`, from an account that can read the Golem repository.
4. Compile the project using the Gradle task `assemble` to properly shade all project dependencies:
    ```bash
    ./gradlew assemble
    ```

5. Copy the generated jar files from `./build` into your server's `plugins` folder.
6. In your plugins folder, make sure to also include ProtocolLib and LibsDisguises as they are required dependencies.
7. Start your server and wait for all plugins to load. You should get an error saying that the server couldn't establish a connection to the database.
8. In the generated plugin folders, open the `config.yml` file in each one of them and fill in the required information.
    * NOTE: You only need to do this if you are not using the bundled docker solution
    * For `Core` specifically, fill in all database details:
        * `ip`: The host of your Postgres server
        * `databaseName`: The name of the database to use
        * `username`: The username of an account with access to the database
        * `password`: The password of the account with access to the database
9. Restart your server.
