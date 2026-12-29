package com.universium.webcraft.loader.fml.common;

import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;

@Retention(RetentionPolicy.CLASS)
public @interface Mod {
    String value();

    com.universium.webcraft.loader.api.distmarker.Dist[] dist() default {};
}
