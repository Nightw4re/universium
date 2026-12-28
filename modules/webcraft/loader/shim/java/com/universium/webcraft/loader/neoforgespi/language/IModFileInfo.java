package com.universium.webcraft.loader.neoforgespi.language;

import com.universium.webcraft.loader.neoforgespi.locating.IModFile;

public interface IModFileInfo {
    IModFile getFile();

    String getLicense();

    IConfigurable getConfig();
}
