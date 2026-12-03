package me.mykindos.betterpvp.core.effects;

import dagger.Lazy;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import lombok.CustomLog;
import me.mykindos.betterpvp.core.effects.events.EffectExpireEvent;
import me.mykindos.betterpvp.core.effects.events.EffectReceiveEvent;
import me.mykindos.betterpvp.core.framework.manager.Manager;
import me.mykindos.betterpvp.core.utilities.UtilEffect;
import me.mykindos.betterpvp.core.utilities.UtilServer;
import org.bukkit.Bukkit;
import org.bukkit.entity.LivingEntity;
import org.bukkit.potion.PotionEffect;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.lang.ref.WeakReference;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Predicate;
import java.util.stream.Collectors;

@Singleton
@CustomLog
public class EffectManager extends Manager<String, ConcurrentHashMap<String, List<Effect>>> {

    // Thread-safe cache for effect type names
    private static final ConcurrentHashMap<Class<? extends EffectType>, String> EFFECT_TYPE_NAMES = new ConcurrentHashMap<>();

    // Services the context holds, such as damage processing, need the effect manager themselves
    private final Lazy<EffectContext> context;


    /**
     * @see EffectManager#addEffect(LivingEntity, LivingEntity, EffectType, String, int, long, boolean, boolean, boolean, Predicate)
     */
    public EffectReceiveEvent addEffect(LivingEntity target, EffectType type, long length) {
        return addEffect(target, type, type.defaultAmplifier(), length);
    }

    /**
     * @see EffectManager#addEffect(LivingEntity, LivingEntity, EffectType, String, int, long, boolean, boolean, boolean, Predicate)
     */
    public EffectReceiveEvent addEffect(LivingEntity target, EffectType type, int level, long length) {
        return addEffect(target, null, type, level, length);
    }

    /**
     * @see EffectManager#addEffect(LivingEntity, LivingEntity, EffectType, String, int, long, boolean, boolean, boolean, Predicate)
     */
    public EffectReceiveEvent addEffect(LivingEntity target, EffectType type, String name, int level, long length) {
        return addEffect(target, null, type, name, level, length);
    }

    /**
     * @see EffectManager#addEffect(LivingEntity, LivingEntity, EffectType, String, int, long, boolean, boolean, boolean, Predicate)
     */
    public EffectReceiveEvent addEffect(LivingEntity target, EffectType type, String name, int level, long length, boolean overwrite) {
        return addEffect(target, null, type, name, level, length, overwrite);
    }

    /**
     * @see EffectManager#addEffect(LivingEntity, LivingEntity, EffectType, String, int, long, boolean, boolean, boolean, Predicate)
     */
    public EffectReceiveEvent addEffect(LivingEntity target, LivingEntity applier, EffectType type, long length) {
        return addEffect(target, applier, type, type.defaultAmplifier(), length);
    }

    /**
     * @see EffectManager#addEffect(LivingEntity, LivingEntity, EffectType, String, int, long, boolean, boolean, boolean, Predicate)
     */
    public EffectReceiveEvent addEffect(LivingEntity target, LivingEntity applier, EffectType type, long length, Predicate<LivingEntity> removalPredicate) {
        return addEffect(target, applier, type, "", type.defaultAmplifier(), length, removalPredicate);
    }

    /**
     * @see EffectManager#addEffect(LivingEntity, LivingEntity, EffectType, String, int, long, boolean, boolean, boolean, Predicate)
     */
    public EffectReceiveEvent addEffect(LivingEntity target, LivingEntity applier, EffectType type, int level, long length) {
        return addEffect(target, applier, type, "", level, length);
    }

    /**
     * @see EffectManager#addEffect(LivingEntity, LivingEntity, EffectType, String, int, long, boolean, boolean, boolean, Predicate)
     */
    public EffectReceiveEvent addEffect(LivingEntity target, LivingEntity applier, EffectType type, String name, int level, long length) {
        return addEffect(target, applier, type, name, level, length, false);
    }

    /**
     * @see EffectManager#addEffect(LivingEntity, LivingEntity, EffectType, String, int, long, boolean, boolean, boolean, Predicate)
     */
    public EffectReceiveEvent addEffect(LivingEntity target, LivingEntity applier, EffectType type, String name, int level, long length, Predicate<LivingEntity> removalPredicate) {
        return addEffect(target, applier, type, name, level, length, false, false, true, removalPredicate);
    }

    /**
     * @see EffectManager#addEffect(LivingEntity, LivingEntity, EffectType, String, int, long, boolean, boolean, boolean, Predicate)
     */
    public EffectReceiveEvent addEffect(LivingEntity target, LivingEntity applier, EffectType type, String name, int level, long length, boolean overwrite) {
        return addEffect(target, applier, type, name, level, length, overwrite, false);
    }

    /**
     * @see EffectManager#addEffect(LivingEntity, LivingEntity, EffectType, String, int, long, boolean, boolean, boolean, Predicate)
     */
    public EffectReceiveEvent addEffect(LivingEntity target, LivingEntity applier, EffectType type, String name, int level, long length, boolean overwrite, boolean permanent) {
        return addEffect(target, applier, type, name, level, length, overwrite, permanent, true, null);
    }

    /**
     * @see EffectManager#addEffect(LivingEntity, LivingEntity, EffectType, String, int, long, boolean, boolean, boolean, Predicate)
     */
    public EffectReceiveEvent addEffect(@NotNull LivingEntity target, @Nullable LivingEntity applier, @NotNull EffectType type, @NotNull String name, int level, long length, boolean overwrite, boolean permanent, @Nullable Predicate<LivingEntity> removalPredicate) {
        return addEffect(target, applier, type, name, level, length, overwrite, permanent, true, removalPredicate);
    }

    /**
     * Give the effect specified to the target
     *
     * @param target           the target of the effect
     * @param applier          who applied the effect default {@code null}
     * @param type             the {@link EffectType} of this effect
     * @param name             the name of this effect default {@code ""}
     * @param level            the level of this effect default {@link EffectType#defaultAmplifier()}
     * @param length           the length of this effect in ms
     * @param overwrite        whether to overwrite an effect with the same name or add a new effect default {@code false}
     * @param permanent        whether this effect is permanent default {@code false}
     * @param showParticles    whether to show particles (for vanilla effects) default {@code true}
     * @param removalPredicate when this effect should be removed early default {@code null}
     */
    public EffectReceiveEvent addEffect(@NotNull LivingEntity target, @Nullable LivingEntity applier, @NotNull EffectType type, @NotNull String name, int level, long length, boolean overwrite, boolean permanent, boolean showParticles, @Nullable Predicate<LivingEntity> removalPredicate) {
        Effect effect = new Effect(target.getUniqueId().toString(), applier, type, name, level, length, permanent, showParticles, removalPredicate);
        return addEffect(target, effect, overwrite);
    }

    @Inject
    EffectManager(Lazy<EffectContext> context) {
        this.context = context;
    }

    public EffectReceiveEvent addEffect(LivingEntity target, Effect effect) {
        return addEffect(target, effect, false);
    }

    public EffectReceiveEvent addEffect(LivingEntity target, Effect effect, boolean overwrite) {
        EffectReceiveEvent event = UtilServer.callEvent(new EffectReceiveEvent(target, effect));
        EffectType type = effect.getEffectType();
        if (!event.isCancelled()) {
            if (target.isDead()) {
                return event;
            }

            if (!type.canStack()) {
                if (hasEffect(target, effect.getEffectType())) {
                    removeEffect(target, effect.getEffectType());
                }
            }

            if (overwrite) {
                Effect overwriteEffect = getEffect(target, type, effect.getName()).orElse(null);
                if (overwriteEffect != null) {
                    overwriteEffect.setAmplifier(effect.getAmplifier());
                    overwriteEffect.setLength(effect.getLength() - System.currentTimeMillis());

                    //if (effect.getEffectType() instanceof VanillaEffectType vanillaEffectType) {
                    //    vanillaEffectType.checkActive(target, effect, context.get());
                    //}

                    return event;
                }
            }

            Optional<ConcurrentHashMap<String, List<Effect>>> effectsOptional = getObject(target.getUniqueId().toString()).or(() -> {
                ConcurrentHashMap<String, List<Effect>> effects = new ConcurrentHashMap<>();
                addObject(target.getUniqueId().toString(), effects);
                return Optional.of(effects);
            });

            if (effectsOptional.isPresent()) {
                ConcurrentHashMap<String, List<Effect>> effects = effectsOptional.get();
                List<Effect> effectList = effects.computeIfAbsent(type.getName(), k -> Collections.synchronizedList(new ArrayList<>()));
                effectList.add(effect);
                effect.getEffectType().onReceive(target, effect, context.get());
            }
        }
        return event;
    }


    public Optional<Effect> getEffect(@Nullable LivingEntity target, EffectType type) {
        if (target == null) {
            return Optional.empty();
        }
        Optional<ConcurrentHashMap<String, List<Effect>>> effectsOptional = getObject(target.getUniqueId().toString());
        if (effectsOptional.isPresent()) {
            ConcurrentHashMap<String, List<Effect>> effects = effectsOptional.get();
            List<Effect> effectList = effects.get(type.getName());
            if (effectList != null) {
                return new java.util.ArrayList<>(effectList).stream().filter(effect -> effect.getUuid().equalsIgnoreCase(target.getUniqueId().toString())
                                && effect.getEffectType() == type)
                        .max(Comparator.comparingInt(Effect::getAmplifier));

            }
        }

        return Optional.empty();
    }

    public Optional<Effect> getEffect(@Nullable LivingEntity target, EffectType type, String name) {
        if (target == null) return Optional.empty();
        Optional<ConcurrentHashMap<String, List<Effect>>> effectsOptional = getObject(target.getUniqueId().toString());
        if (effectsOptional.isPresent()) {
            ConcurrentHashMap<String, List<Effect>> effects = effectsOptional.get();
            List<Effect> effectList = effects.get(type.getName());
            if (effectList != null) {
                return effectList.stream().filter(effect -> effect.getEffectType() == type && effect.getName().equalsIgnoreCase(name))
                        .max(Comparator.comparingInt(Effect::getAmplifier));
            }

        }

        return Optional.empty();

    }

    public boolean hasEffect(@Nullable LivingEntity target, EffectType type) {
        return getEffect(target, type).isPresent();
    }

    public boolean hasEffect(@Nullable LivingEntity target, EffectType type, String name) {
        return getEffect(target, type, name).isPresent();
    }

    public List<Effect> getEffects(@Nullable LivingEntity target, Class<? extends EffectType> typeClass) {
        if (target == null) return List.of();
        Optional<ConcurrentHashMap<String, List<Effect>>> effectsOptional = getObject(target.getUniqueId().toString());
        if (effectsOptional.isPresent()) {

            // Get the name for this effect type class (from cache or compute it)
            String effectName = EFFECT_TYPE_NAMES.computeIfAbsent(typeClass, cls -> {
                // Find an existing instance of this class in the registered effects
                return EffectTypes.getEffectTypes().stream()
                        .filter(effectType -> effectType.getClass().equals(cls))
                        .findFirst()
                        .map(EffectType::getName)
                        .orElse(null);
            });

            ConcurrentHashMap<String, List<Effect>> effects = effectsOptional.get();
            return effects.getOrDefault(effectName, Collections.synchronizedList(new ArrayList<>()));

        } else {
            return Collections.synchronizedList(new ArrayList<>());
        }
    }

    public Set<LivingEntity> getAllEntitiesWithEffects() {
        return objects.keySet().stream()
                .map(uuidString -> {
                    UUID uuid = UUID.fromString(uuidString);
                    return Bukkit.getEntity(uuid);
                })
                .filter(entity -> entity instanceof LivingEntity)
                .map(entity -> (LivingEntity) entity)
                .collect(Collectors.toSet());
    }

    public void removeEffect(LivingEntity target, EffectType type) {
        removeEffect(target, type, true);
    }

    public void removeEffect(LivingEntity target, EffectType type, boolean notify) {
        Optional<ConcurrentHashMap<String, List<Effect>>> effectsOptional = getObject(target.getUniqueId().toString());
        effectsOptional.ifPresent(effects -> {
            List<Effect> effectList = effects.get(type.getName());
            if (effectList == null) return;
            effectList.removeIf(effect -> {
                try {
                    if (effect.getEffectType() instanceof VanillaEffectType vanillaEffectType) {
                        vanillaEffectType.onExpire(target, effect, notify, context.get());
                    }

                    UtilServer.callEvent(new EffectExpireEvent(target, effect, notify));
                    return true;
                } catch (Exception e) {
                    log.error("Error while removing effect {} from {}: ", effect.getEffectType().getName(), target.getName(), e).submit();
                    return false;
                }
            });
        });

    }

    public void removeEffect(LivingEntity target, EffectType type, String name) {
        removeEffect(target, type, name, true);
    }

    public void removeEffect(LivingEntity target, EffectType type, String name, boolean notify) {
        Optional<ConcurrentHashMap<String, List<Effect>>> effectsOptional = getObject(target.getUniqueId().toString());
        effectsOptional.ifPresent(effects -> {
            List<Effect> effectList = effects.get(type.getName());
            if (effectList == null) return;
            effectList.removeIf(effect -> {
                if (effect.getName().equalsIgnoreCase(name)) {
                    UtilServer.callEvent(new EffectExpireEvent(target, effect, notify));
                    return true;
                }
                return false;
            });
        });

    }


    public void removeAllEffects(LivingEntity target) {
        ConcurrentHashMap<String, List<Effect>> effects = objects.getOrDefault(target.getUniqueId().toString(), new ConcurrentHashMap<>());
        effects.values().removeIf(effectList -> {

            effectList.removeIf(effect -> {
                if (effect.getEffectType() == EffectTypes.PROTECTION) {
                    return false;
                }

                if (!effect.isPermanent()) {
                    UtilServer.callEvent(new EffectExpireEvent(target, effect, true));
                    return true;
                }

                return false;
            });

            return effectList.isEmpty();
        });

    }

    public void removeNegativeEffects(LivingEntity target) {
        for (PotionEffect pot : target.getActivePotionEffects()) {
            if (UtilEffect.isNegativePotionEffect(pot)) {
                target.removePotionEffect(pot.getType());
            }
        }

        ConcurrentHashMap<String, List<Effect>> effects = objects.getOrDefault(target.getUniqueId().toString(), new ConcurrentHashMap<>());
        effects.values().removeIf(effectList -> {

            effectList.removeIf(effect -> {
                if (!effect.getEffectType().isNegative()) return false;
                if (effect.getEffectType().mustBeManuallyRemoved()) return false;
                WeakReference<LivingEntity> applierRef = effect.getApplier();
                if(applierRef != null) {
                    LivingEntity applier = applierRef.get();
                    if(applier != null && applier.equals(target)) return false;
                }

                if (effect.getEffectType() instanceof VanillaEffectType vanillaEffectType) {
                    vanillaEffectType.onExpire(target, effect, true, context.get());
                }

                UtilServer.callEvent(new EffectExpireEvent(target, effect, true));

                return true;
            });

            return effectList.isEmpty();
        });


        target.setFireTicks(0);
    }

    public long getDuration(LivingEntity target, EffectType type) {

        Optional<ConcurrentHashMap<String, List<Effect>>> effectsOptional = getObject(target.getUniqueId().toString());
        if (effectsOptional.isPresent()) {
            List<Effect> effects = effectsOptional.get().get(type.getName());
            if (effects != null) {
                return effects.stream()
                        .map(Effect::getRemainingDuration)
                        .max(Long::compareTo)
                        .orElse(0L);
            }
        }

        return 0L;
    }

    public List<Effect> getAllEffects(UUID id) {
        final Optional<ConcurrentHashMap<String, List<Effect>>> effectsOptional = getObject(id.toString());
        if (effectsOptional.isEmpty()) return Collections.synchronizedList(List.of());
        final ConcurrentHashMap<String, List<Effect>> effects = effectsOptional.get();
        return Collections.synchronizedList(effects.values().stream().flatMap(List::stream).collect(Collectors.toList()));
    }

}
