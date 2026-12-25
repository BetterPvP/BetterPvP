package me.mykindos.betterpvp.clans.display;

import me.mykindos.betterpvp.clans.clans.Clan;
import me.mykindos.betterpvp.clans.clans.ClanManager;
import me.mykindos.betterpvp.clans.clans.ClanRelation;
import me.mykindos.betterpvp.clans.world.camp.Camps;
import me.mykindos.betterpvp.clans.world.camp.protection.CampGrounds;
import me.mykindos.betterpvp.core.client.gamer.Gamer;
import me.mykindos.betterpvp.core.components.clans.data.ClanMember;
import me.mykindos.betterpvp.core.world.zone.GlobalBounds;
import me.mykindos.betterpvp.core.world.zone.Zone;
import me.mykindos.betterpvp.core.world.zone.ZoneManager;
import net.kyori.adventure.key.Key;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.TextComponent;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.entity.Player;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.OptionalLong;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

@DisplayName("The top of the screen")
class ClanHudInfoTest {

    private final World world = mock(World.class);
    private final ClanManager clans = mock(ClanManager.class);
    private final Camps camps = mock(Camps.class);
    private final ZoneManager zones = mock(ZoneManager.class);
    private final ClanHudInfo hud = new ClanHudInfo(clans, zones, new ClanInfoModel(clans, camps));
    private final Clan clan = mock(Clan.class);
    private final List<ClanMember> members = new ArrayList<>();
    private final Gamer gamer = mock(Gamer.class);
    private Player player;

    @BeforeEach
    void setUp() {
        player = member("Alice", 0);
        when(player.canSee(any(Player.class))).thenReturn(true);
        when(gamer.getPlayer()).thenReturn(player);
        when(clan.getMembers()).thenReturn(members);
        when(clans.getClanByPlayer(player)).thenReturn(Optional.of(clan));
    }

    @Test
    @DisplayName("lists the clanmates near the player by name, and leaves out far, hidden and offline ones")
    void nearbyClanmates() {
        member("Tovan", 10);
        member("Mira", 60);
        member("FarAway", 65);
        final Player hidden = member("Hidden", 5);
        when(player.canSee(hidden)).thenReturn(false);
        final Player elsewhere = member("Elsewhere", 5);
        when(elsewhere.getWorld()).thenReturn(mock(World.class));
        members.add(mock(ClanMember.class));

        assertEquals(List.of("Mira", "Tovan"), names(hud.render(gamer)));
    }

    @Test
    @DisplayName("keeps the five nearest when there are more")
    void theNearestFive() {
        List.of("F", "E", "D", "C", "B").forEach(name -> member(name, name.charAt(0) - 'A'));
        member("A", 40);

        assertEquals(List.of("B", "C", "D", "E", "F"), names(hud.render(gamer)));
    }

    @Test
    @DisplayName("has no panel without clanmates near, or without a clan")
    void noPanel() {
        assertEquals(List.of(), names(hud.render(gamer)));

        member("Mira", 5);
        when(clans.getClanByPlayer(player)).thenReturn(Optional.empty());
        assertEquals(List.of(), names(hud.render(gamer)));
    }

    @Test
    @DisplayName("is only drawn again when something on it changes")
    void drawnOnChange() {
        final Player mira = member("Mira", 5);
        final Component first = hud.render(gamer);
        assertSame(first, hud.render(gamer));

        when(mira.getHealth()).thenReturn(10.0);
        assertNotSame(first, hud.render(gamer));
    }

    @Test
    @DisplayName("has a stone in the colour of whose land it is")
    void stones() {
        assertEquals(ClanHudFrame.stone(ClanRelation.SELF), ClanHudFrame.stone(ClanRelation.SAFE));
        assertEquals(ClanHudFrame.stone(ClanRelation.ALLY), ClanHudFrame.stone(ClanRelation.ALLY_TRUST));
        final long different = List.of(ClanRelation.SELF, ClanRelation.ALLY, ClanRelation.NEUTRAL, ClanRelation.ENEMY, ClanRelation.PILLAGE)
                .stream().map(ClanHudFrame::stone).distinct().count();
        assertEquals(5, different);
        assertTrue(texts(hud.render(gamer)).stream()
                .anyMatch(text -> ClanHudFrame.stone(null).equals(text.color())), "nobody's land is grey");
    }

    @Test
    @DisplayName("shows whose camp the player is in")
    void campsHaveAnOwner() {
        final Clan host = mock(Clan.class);
        when(camps.clanOf(world)).thenReturn(OptionalLong.of(7));
        when(clans.getClanById(7L)).thenReturn(Optional.of(host));
        when(clans.getRelation(clan, host)).thenReturn(ClanRelation.ALLY);
        final Zone camp = Zone.builder().key(Key.key("clans", "camp")).displayName(Component.text("Camp"))
                .tag(CampGrounds.TAG).bounds(GlobalBounds.world(world)).build();
        when(zones.getZone(player)).thenReturn(camp);

        final List<TextComponent> texts = texts(hud.render(gamer));
        assertTrue(texts.stream().anyMatch(text -> text.content().equals("Camp")));
        assertTrue(texts.stream().anyMatch(text -> ClanHudFrame.stone(ClanRelation.ALLY).equals(text.color())));
    }

    private Player member(String name, double distance) {
        final Player mate = mock(Player.class);
        final UUID id = UUID.randomUUID();
        when(mate.getUniqueId()).thenReturn(id);
        when(mate.getName()).thenReturn(name);
        when(mate.getWorld()).thenReturn(world);
        when(mate.getLocation()).thenReturn(new Location(world, distance, 64, 0));
        when(mate.locale()).thenReturn(Locale.ENGLISH);
        final AttributeInstance maxHealth = mock(AttributeInstance.class);
        when(maxHealth.getValue()).thenReturn(20.0);
        when(mate.getAttribute(Attribute.MAX_HEALTH)).thenReturn(maxHealth);
        when(mate.getHealth()).thenReturn(20.0);
        final ClanMember member = mock(ClanMember.class);
        when(member.getPlayer()).thenReturn(mate);
        members.add(member);
        return mate;
    }

    private static List<String> names(Component hud) {
        return texts(hud).stream()
                .filter(text -> text.font() != null && text.font().value().startsWith("hud_top_name_"))
                .map(TextComponent::content)
                .toList();
    }

    private static List<TextComponent> texts(Component hud) {
        return hud.children().stream().filter(TextComponent.class::isInstance).map(TextComponent.class::cast).toList();
    }
}
