package me.mykindos.betterpvp.champions.item.ability;

import me.mykindos.betterpvp.core.locale.Translations;

import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.Setter;
import me.mykindos.betterpvp.champions.champions.ChampionsManager;
import me.mykindos.betterpvp.core.combat.throwables.ThrowableItem;
import me.mykindos.betterpvp.core.combat.throwables.ThrowableListener;
import me.mykindos.betterpvp.core.cooldowns.CooldownManager;
import me.mykindos.betterpvp.core.framework.CoreNamespaceKeys;
import me.mykindos.betterpvp.core.interaction.CooldownInteraction;
import me.mykindos.betterpvp.core.interaction.DisplayedInteraction;
import me.mykindos.betterpvp.core.interaction.InteractionResult;
import me.mykindos.betterpvp.core.interaction.actor.InteractionActor;
import me.mykindos.betterpvp.core.interaction.context.InteractionContext;
import me.mykindos.betterpvp.core.item.ItemInstance;
import me.mykindos.betterpvp.core.utilities.block.BlockKinds;
import me.mykindos.betterpvp.core.utilities.model.SoundEffect;
import me.mykindos.betterpvp.core.world.blocks.DestroyStrategy;
import me.mykindos.betterpvp.core.world.blocks.RestoreBlock;
import me.mykindos.betterpvp.core.world.blocks.WorldBlockHandler;
import net.kyori.adventure.text.Component;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.block.Block;
import org.bukkit.entity.Item;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.UUID;

@Getter
@Setter
@EqualsAndHashCode(callSuper = false, onlyExplicitlyIncluded = true)
public class ThrowingWebAbility extends CooldownInteraction implements ThrowableListener, DisplayedInteraction {

    @EqualsAndHashCode.Include
    private double duration;
    @EqualsAndHashCode.Include
    private double cooldown;
    @EqualsAndHashCode.Include
    private double throwableExpiry;

    private final ChampionsManager championsManager;
    private final WorldBlockHandler blockHandler;

    public ThrowingWebAbility(ChampionsManager championsManager, WorldBlockHandler blockHandler, CooldownManager cooldownManager) {
        super("throwing_web", cooldownManager);
        this.championsManager = championsManager;
        this.blockHandler = blockHandler;
    }

    @Override
    public @NotNull Component getDisplayName() {
        return Translations.component("champions.ability.throwing-web.name");
    }

    @Override
    public @NotNull Component getDisplayDescription() {
        return Translations.component("champions.ability.throwing-web.description");
    }

    @Override
    public double getCooldown(InteractionActor actor) {
        return cooldown;
    }

    @Override
    protected @NotNull InteractionResult doCooldownExecute(@NotNull InteractionActor actor, @NotNull InteractionContext context,
                                                            @Nullable ItemInstance itemInstance, @Nullable ItemStack itemStack) {
        if (!(actor.getEntity() instanceof Player player)) {
            return new InteractionResult.Fail(InteractionResult.FailReason.CONDITIONS);
        }

        // Launch the web
        Item item = player.getWorld().dropItem(player.getEyeLocation(), new ItemStack(Material.COBWEB));
        item.getItemStack().editMeta(meta -> {
            meta.getPersistentDataContainer().set(CoreNamespaceKeys.UUID_KEY, PersistentDataType.STRING, UUID.randomUUID().toString());
        });
        item.setVelocity(player.getLocation().getDirection().multiply(1.8));
        ThrowableItem throwableItem = new ThrowableItem(this, item, player, "Throwing Web", (long) (throwableExpiry * 1000L), true);
        throwableItem.setCollideGround(true);
        throwableItem.getImmunes().add(player);
        championsManager.getThrowables().addThrowable(throwableItem);
        return InteractionResult.Success.ADVANCE;
    }

    @Override
    public void onThrowableHit(ThrowableItem throwableItem, LivingEntity thrower, LivingEntity hit) {
        handleWebCollision(throwableItem);
    }

    @Override
    public void onThrowableHitGround(ThrowableItem throwableItem, LivingEntity thrower, org.bukkit.Location location) {
        handleWebCollision(throwableItem);
    }

    private void handleWebCollision(ThrowableItem throwableItem) {
        Block block = throwableItem.getItem().getLocation().getBlock();
        if (BlockKinds.airFoliage(block) && block.isPassable()) {
            final LivingEntity thrower = throwableItem.getThrower();
            if (thrower != null && thrower.isValid()) {
                new SoundEffect(Sound.BLOCK_NOTE_BLOCK_HARP, 2f, 1f).play(thrower);
            }

            final RestoreBlock throwingWeb = blockHandler.addRestoreBlock(thrower,
                    block,
                    Material.COBWEB,
                    (long) (duration * 1000L),
                    true,
                    "throwing_web");
            if (throwingWeb == null) {
                throwableItem.getItem().remove();
                return;
            }
            throwingWeb.setDestroyStrategy(DestroyStrategy.BREAKABLE);
            Particle.BLOCK.builder().data(Material.COBWEB.createBlockData())
                    .location(block.getLocation()).count(1).receivers(30).speed(0).spawn();
            new SoundEffect(Sound.ENTITY_TURTLE_EGG_BREAK, 0.7f, 1f).play(block.getLocation());
            Particle.ITEM_SNOWBALL.builder()
                    .count(30)
                    .offset(0.5, 0.5, 0.5)
                    .speed(0.1)
                    .location(block.getLocation().toCenterLocation())
                    .receivers(60)
                    .spawn();
        }
        throwableItem.getItem().remove();
    }
}
