package me.mykindos.betterpvp.core.scene.npc;

import lombok.Getter;
import me.mykindos.betterpvp.core.utilities.model.SoundTakes;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Arrays;
import java.util.List;

/**
 * How an NPC sounds, which follows from the skin or model it looks like.
 */
@Getter
public enum NpcVoice {

    OLD_MAN(Takes.OLD_MAN, Takes.HUM,
            "npc_librarian", "settler_steward", "skin_attuner", "skin_farmer", "skin_navigator", "skin_resident_6",
            "skin_dock_1_navigator", "skin_dock_2_fisherman", "skin_dock_5_ferryman", "skin_farmer_1_straw_hat",
            "skin_farmer_6_miller", "skin_merchant_3_auctioneer", "skin_scholar_1_attuner", "skin_scholar_2_librarian",
            "skin_steward_1_old_steward"),

    OLD_WOMAN(Takes.OLD_WOMAN, Takes.WOMAN_HUM,
            "skin_resident_2", "skin_dock_6_fishwife", "skin_steward_2_hall_stewardess", "skin_townsfolk_2_grandmother"),

    WOMAN(Takes.WOMAN, Takes.SIGH,
            "skin_resident_3", "skin_resident_7", "skin_resident_8", "skin_resident_12", "skin_builder_2_carpenter",
            "skin_builder_7_plasterer", "skin_dock_3_net_mender", "skin_farmer_2_harvest_hand",
            "skin_farmer_4_orchard_keeper", "skin_farmer_7_dairymaid", "skin_merchant_4_spice_trader",
            "skin_merchant_5_cloth_seller", "skin_smith_2_smith_with_a_braid", "skin_townsfolk_4_weaver",
            "skin_townsfolk_10_flower_seller"),

    /** Lifts and carries for a living. */
    LABOURER(Takes.GUARD, Takes.LIFTING,
            "settler_builder", "skin_block_merchant", "skin_lumberjack", "skin_resource_merchant",
            "skin_builder_1_old_mason", "skin_builder_3_thatcher", "skin_builder_4_stone_hauler",
            "skin_builder_5_master_builder", "skin_builder_6_roofer", "skin_dock_4_deckhand",
            "skin_lumberjack_1_big_beard", "skin_lumberjack_2_forester", "skin_lumberjack_3_old_woodcutter",
            "skin_lumberjack_4_sawyer", "skin_merchant_2_block_seller", "skin_townsfolk_7_stable_hand"),

    /** Smiths and fighters. */
    GRUFF(Takes.GUARD, Takes.HRRM,
            "scene_guards", "skin_blacksmith", "skin_dark_knight", "skin_reforger", "skin_resident_10",
            "skin_smith_1_blacksmith", "skin_smith_3_old_armourer", "skin_smith_4_apprentice", "skin_smith_5_reforger",
            "skin_townsfolk_8_old_soldier"),

    /** Every man whose looks don't say more. */
    TOWNSMAN(Takes.INNKEEPER, Takes.HUM);

    /** What a player hears when they click the NPC. */
    private final SoundTakes click;
    /** What the NPC lets out by itself now and then. */
    private final SoundTakes background;
    private final List<String> looks;

    NpcVoice(SoundTakes click, SoundTakes background, String... looks) {
        this.click = click;
        this.background = background;
        this.looks = List.of(looks);
    }

    /** The voice of someone with {@code skin}. */
    public static @NotNull NpcVoice ofSkin(@NotNull String skin) {
        final NpcVoice voice = ofModel(skin);
        return voice == null ? TOWNSMAN : voice;
    }

    /** The voice of {@code model} without a skin, or null when it isn't known to be a person. A portal says nothing. */
    public static @Nullable NpcVoice ofModel(@NotNull String model) {
        return Arrays.stream(values()).filter(voice -> voice.looks.contains(model)).findFirst().orElse(null);
    }

    /** Shared between voices, so two NPCs that share a recording don't repeat each other. */
    private static final class Takes {
        private static final float BACKGROUND_VOLUME = 0.6f;

        private static final SoundTakes OLD_MAN = new SoundTakes("npc.click.old_man", 3, 1f);
        private static final SoundTakes OLD_WOMAN = new SoundTakes("npc.click.old_woman", 2, 1f);
        private static final SoundTakes WOMAN = new SoundTakes("npc.click.market_woman", 2, 1f);
        private static final SoundTakes INNKEEPER = new SoundTakes("npc.click.innkeeper", 2, 1f);
        private static final SoundTakes GUARD = new SoundTakes("npc.click.guard", 2, 1f);
        private static final SoundTakes HUM = new SoundTakes("npc.background.farmer_hum", 2, BACKGROUND_VOLUME);
        private static final SoundTakes WOMAN_HUM = new SoundTakes("npc.background.old_woman_hum", 2, BACKGROUND_VOLUME);
        private static final SoundTakes SIGH = new SoundTakes("npc.background.sigh", 2, BACKGROUND_VOLUME);
        private static final SoundTakes LIFTING = new SoundTakes("npc.background.lifting", 3, BACKGROUND_VOLUME);
        private static final SoundTakes HRRM = new SoundTakes("npc.background.hrrm", 2, BACKGROUND_VOLUME);
    }
}
