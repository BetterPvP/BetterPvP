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
- [ModelEngine](https://www.spigotmc.org/resources/modelengine.79477/) (soft, used by: Clans, Game)

- A Postgres server ([Bundled](docker))
## Development Setup
1. Clone this repository and open it with your IDE of choice:
    ```bash
    git clone https://github.com/Mykindos/BetterPvP.git
    ```
    Then run `git switch camps/main`. Work happens there until the camps update merges into `master`, the branch a clone starts on.
2. Create your Postgres server. If you have Docker installed, you can use the bundled `docker-compose.yml` file to create both servers by running the `setup.sh` script in the `docker` folder
3. Compile the project using the Gradle task `assemble` to properly shade all project dependencies:
    ```bash
    ./gradlew assemble
    ```

4. Copy the generated jar files from `./build` into your server's `plugins` folder.
5. In your plugins folder, make sure to also include ProtocolLib and LibsDisguises as they are required dependencies.
6. Start your server and wait for all plugins to load. You should get an error saying that the server couldn't establish a connection to the database.
7. In the generated plugin folders, open the `config.yml` file in each one of them and fill in the required information.
    * NOTE: You only need to do this if you are not using the bundled docker solution
    * For `Core` specifically, fill in all database details:
        * `ip`: The host of your Postgres server
        * `databaseName`: The name of the database to use
        * `username`: The username of an account with access to the database
        * `password`: The password of the account with access to the database
8. Restart your server.
