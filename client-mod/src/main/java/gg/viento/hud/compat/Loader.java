package gg.viento.hud.compat;

import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.nio.file.Path;
import java.nio.file.Paths;
import net.fabricmc.loader.api.FabricLoader;

/**
 * The two questions Viento asks the mod loader. The same classes run on Fabric, Quilt, Forge and
 * NeoForge, so Forge and NeoForge are asked by reflection (their API moved between versions).
 */
public final class Loader {
    private static final String FORGE = "net.minecraftforge.fml.loading.";
    private static final String NEO = "net.neoforged.fml.loading.";
    /** Package of the FML loader classes, "" on Fabric and Quilt. */
    private static final String FML = exists(NEO + "FMLPaths") ? NEO : exists(FORGE + "FMLPaths") ? FORGE : "";

    private Loader() {
    }

    private static boolean exists(String cls) {
        try {
            Class.forName(cls, false, Loader.class.getClassLoader());
            return true;
        } catch (Throwable t) {
            return false;
        }
    }

    public static String name() {
        return FML.equals(NEO) ? "neoforge" : FML.equals(FORGE) ? "forge" : "fabric";
    }

    public static Path configDir() {
        if (FML.isEmpty()) return FabricSide.configDir();
        try {
            Object paths = Class.forName(FML + "FMLPaths").getField("CONFIGDIR").get(null);
            return (Path) paths.getClass().getMethod("get").invoke(paths);
        } catch (Throwable t) {
            return Paths.get("config");
        }
    }

    public static boolean isModLoaded(String id) {
        if (FML.isEmpty()) return FabricSide.isModLoaded(id);
        try {
            Method find = Class.forName(FML + "LoadingModList").getMethod("getModFileById", String.class);
            Object list = Modifier.isStatic(find.getModifiers()) ? null : loadingModList(); // static in Forge 26
            return find.invoke(list, id.replace('-', '_')) != null;
        } catch (Throwable t) {
            return false;
        }
    }

    /** The list that is complete before mixins are applied (ModList comes later). */
    static Object loadingModList() throws ReflectiveOperationException {
        Class<?> loader = Class.forName(FML + "FMLLoader");
        Method direct = method(Class.forName(FML + "LoadingModList"), "get");
        if (direct != null) return direct.invoke(null);
        Method current = method(loader, "getCurrent");
        Method list = method(loader, "getLoadingModList");
        if (list == null) throw new NoSuchMethodException("getLoadingModList");
        return list.invoke(current == null ? null : current.invoke(null));
    }

    private static Method method(Class<?> c, String name) {
        try {
            return c.getMethod(name);
        } catch (NoSuchMethodException e) {
            return null;
        }
    }

    /** In its own class so that Fabric's classes are only touched on Fabric. */
    private static final class FabricSide {
        static Path configDir() {
            return FabricLoader.getInstance().getConfigDir();
        }

        static boolean isModLoaded(String id) {
            return FabricLoader.getInstance().isModLoaded(id);
        }
    }
}
