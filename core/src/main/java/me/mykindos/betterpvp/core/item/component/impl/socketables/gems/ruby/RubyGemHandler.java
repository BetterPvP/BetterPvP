package me.mykindos.betterpvp.core.item.component.impl.socketables.gems.ruby;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;

@Singleton
public class RubyGemHandler {

    private final RubyGem rubyGem;

    @Inject
    RubyGemHandler(RubyGem rubyGem) {
        this.rubyGem = rubyGem;
    }

}
