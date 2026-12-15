## Features (in order)
* Configurable joining (mobs (via JSON)/commands) 
<details><summary>Format</summary>

```json5
{
  "server_npcs": [
    {
      // the name of the npc
      "name": "string",

      // the position of the npc
      "position": {
        "x": "number",
        "y": "number",
        "z": "number"
      },
      
      // the name of the backend (must match the entry in "[servers]" of the velocity.toml exactly)
      "server_name": "string",
      
      // a list of mods needed to join the server (empty for no mods required)
      "mods": [
        {
          // the fabric id of the mod
          "id": "string",
          // the name of the mod (used for readability)
          "name": "string",
          // an optional url for the mods download (used for click event)
          "url": "string | null"
        }
      ]
    }
  ],
}
```

```java
import java.util.List;
import net.minestom.server.coordinate.Pos;

public record NpcConfig(List<ServerNpc> serverNpcs) {
    public record ServerNpc(String name, Pos position, String serverName, List<Mod> mods) {}
    public record Mod(String id, String name, @Nullable String url)
}
```
</details>

* Player joins, Server asks if mod is installed
  → (not installed after 5 seconds of no response)
  * Is installed → Ask mod list
    * Stores mods on Player using `Tag<Set<String>>`
  * Isn't installed → Show install link

* Player interacts with mob / runs a command
  * all needed mods are installed → Send Player to the backend
  * some mods are missing → Show the Player the missing mods' names (clickable URL)

