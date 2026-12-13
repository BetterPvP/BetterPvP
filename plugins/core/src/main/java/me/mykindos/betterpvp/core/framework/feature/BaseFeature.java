package me.mykindos.betterpvp.core.framework.feature;

import me.mykindos.betterpvp.core.command.Command;
import me.mykindos.betterpvp.core.utilities.model.Reloadable;
import org.bukkit.event.Listener;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.List;

/**
 * A feature whose injected constructor hands over what it registers, so the constructor is the whole manifest:
 * <pre>{@code
 * @Inject
 * ClanEnergyFeature(ClanEnergyListener listener) {
 *     listen(listener);
 * }
 * }</pre>
 */
public abstract class BaseFeature implements Feature {

    private final List<Listener> listeners = new ArrayList<>();
    private final List<Command> commands = new ArrayList<>();
    private final List<Object> tickers = new ArrayList<>();
    private final List<Reloadable> reloadables = new ArrayList<>();
    private final FeatureContent.Builder content = FeatureContent.builder();

    protected final void listen(Listener... listeners) {
        listen(List.of(listeners));
    }

    protected final void listen(Collection<? extends Listener> listeners) {
        this.listeners.addAll(listeners);
    }

    protected final void command(Command... commands) {
        command(List.of(commands));
    }

    protected final void command(Collection<? extends Command> commands) {
        this.commands.addAll(commands);
    }

    /** Objects with {@code @UpdateEvent} methods that are not listeners. */
    protected final void tick(Object... tickers) {
        tick(List.of(tickers));
    }

    protected final void tick(Collection<?> tickers) {
        this.tickers.addAll(tickers);
    }

    /** Reloaded with the plugin, and once as the feature enables. */
    protected final void reload(Reloadable... reloadables) {
        reload(List.of(reloadables));
    }

    protected final void reload(Collection<? extends Reloadable> reloadables) {
        this.reloadables.addAll(reloadables);
    }

    /** Reloads those of the objects that have settings of their own, such as the items a feature adds. */
    protected final void reloadAny(Collection<?> objects) {
        for (Object object : objects) {
            if (object instanceof Reloadable reloadable) {
                reloadables.add(reloadable);
            }
        }
    }

    /** The items, leaderboards, tips, achievements and smart blocks this feature adds. */
    protected final FeatureContent.Builder provide() {
        return content;
    }

    @Override
    public final Collection<Listener> listeners() {
        return Collections.unmodifiableList(listeners);
    }

    @Override
    public final Collection<Command> commands() {
        return Collections.unmodifiableList(commands);
    }

    @Override
    public final Collection<Object> tickers() {
        return Collections.unmodifiableList(tickers);
    }

    @Override
    public final Collection<Reloadable> reloadables() {
        return Collections.unmodifiableList(reloadables);
    }

    @Override
    public final FeatureContent content() {
        return content.build();
    }
}
