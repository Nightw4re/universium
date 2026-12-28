package com.universium.webcraft.loader.neoforgespi.language;

import java.util.Optional;

public interface IConfigurable {
    /** A declared value of the mod's metadata, addressed by its path. */
    <T> Optional<T> getConfigElement(String... key);
}
