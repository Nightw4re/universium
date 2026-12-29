package com.universium.webcraft.api;

import com.electronwill.nightconfig.core.CommentedConfig;
import com.electronwill.nightconfig.core.UnmodifiableCommentedConfig;
import net.neoforged.fml.config.IConfigSpec;
import net.neoforged.neoforge.common.ModConfigSpec;

import java.util.Map;

/** Loaders other than NeoForge have no installations with the older keys, so the spec is used as it is. */
public record WebCraftLegacySpec(ModConfigSpec delegate, Map<String, String> keys) implements IConfigSpec {
    @Override
    public boolean isEmpty() { return delegate.isEmpty(); }

    @Override
    public boolean isCorrect(UnmodifiableCommentedConfig config) { return delegate.isCorrect(config); }

    @Override
    public void correct(CommentedConfig config) { delegate.correct(config); }

    @Override
    public void acceptConfig(ILoadedConfig loaded) { delegate.acceptConfig(loaded); }
}
