package com.universium.webcraft.api;

import com.electronwill.nightconfig.core.CommentedConfig;
import com.electronwill.nightconfig.core.UnmodifiableCommentedConfig;
import net.neoforged.fml.config.IConfigSpec;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.neoforge.common.ModConfigSpec;

import java.util.Map;

/** Preserves known legacy fields during NeoForge correction until instance configuration is migrated. */
// NeoForge corrects unknown keys before server startup. Keep only known legacy keys until migration commits.
public record WebCraftLegacySpec(ModConfigSpec delegate, Map<String, String> keys) implements IConfigSpec {
    public WebCraftLegacySpec { keys = Map.copyOf(keys); }

    @Override
    public boolean isEmpty() { return delegate.isEmpty(); }

    @Override
    public void validateSpec(ModConfig config) { delegate.validateSpec(config); }

    @Override
    public boolean isCorrect(UnmodifiableCommentedConfig config) {
        return delegate.isCorrect(features(config));
    }

    @Override
    public void correct(CommentedConfig config) {
        var corrected = features(config);
        delegate.correct(corrected);
        keys.keySet().forEach(key -> {
            if (config.contains(key)) corrected.set(key, config.get(key));
            String comment = config.getComment(key);
            if (comment != null) corrected.setComment(key, comment);
        });
        config.clear();
        config.clearComments();
        config.putAll(corrected);
        config.putAllComments(corrected);
    }

    @Override
    public void acceptConfig(ILoadedConfig loaded) {
        if (loaded == null) {
            delegate.acceptConfig(null);
            return;
        }
        var config = loaded.config();
        var legacy = CommentedConfig.inMemory();
        keys.keySet().forEach(key -> {
            if (config.contains(key)) legacy.set(key, config.remove(key));
            String comment = config.removeComment(key);
            if (comment != null) legacy.setComment(key, comment);
        });
        try {
            delegate.acceptConfig(loaded);
        } finally {
            config.putAll(legacy);
            config.putAllComments(legacy);
        }
    }

    private CommentedConfig features(UnmodifiableCommentedConfig config) {
        var features = CommentedConfig.copy(config);
        keys.keySet().forEach(key -> {
            features.remove(key);
            features.removeComment(key);
        });
        return features;
    }
}
