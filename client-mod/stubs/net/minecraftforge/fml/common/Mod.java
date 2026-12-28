package net.minecraftforge.fml.common;

/** Compile-time copy of Forge's annotation (not in the jar; the real one comes from Forge). */
@java.lang.annotation.Retention(java.lang.annotation.RetentionPolicy.RUNTIME)
@java.lang.annotation.Target(java.lang.annotation.ElementType.TYPE)
public @interface Mod {
    String value();
}
