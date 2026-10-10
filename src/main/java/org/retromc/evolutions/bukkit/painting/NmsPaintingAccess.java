package org.retromc.evolutions.bukkit.painting;

import org.bukkit.entity.Painting;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;

final class NmsPaintingAccess {
    private static final String ENTITY_PAINTING_CLASS = "net.minecraft.server.EntityPainting";
    private static final String ENUM_ART_CLASS = "net.minecraft.server.EnumArt";
    private static final String CRAFT_ENTITY_CLASS = "org.bukkit.craftbukkit.entity.CraftEntity";

    private final Class<?> entityPaintingClass;
    private final Method getHandle;
    private final Field artField;
    private final Field directionField;
    private final Method setDirection;
    private final Method fitsHere;

    private final Map<String, Object> artsByTitle = new LinkedHashMap<>();
    private final Map<String, String> canonicalTitles = new LinkedHashMap<>();

    private NmsPaintingAccess() throws ReflectiveOperationException {
        entityPaintingClass = Class.forName(ENTITY_PAINTING_CLASS);
        Class<?> enumArtClass = Class.forName(ENUM_ART_CLASS);

        getHandle = Class.forName(CRAFT_ENTITY_CLASS).getMethod("getHandle");

        artField = findSingleField(entityPaintingClass, enumArtClass);
        directionField = entityPaintingClass.getDeclaredField("a");
        if (directionField.getType() != int.class) {
            throw new NoSuchFieldException("EntityPainting.a is not an int");
        }

        setDirection = entityPaintingClass.getDeclaredMethod("b", int.class);
        if (setDirection.getReturnType() != void.class) {
            throw new NoSuchMethodException("EntityPainting.b(int) does not return void");
        }

        fitsHere = entityPaintingClass.getDeclaredMethod("h");
        if (fitsHere.getReturnType() != boolean.class) {
            throw new NoSuchMethodException("EntityPainting.h() does not return a boolean");
        }

        Field titleField = findSingleField(enumArtClass, String.class);
        Object[] arts = enumArtClass.getEnumConstants();
        if (arts == null || arts.length == 0) {
            throw new IllegalStateException("EnumArt has no constants");
        }

        for (Object art : arts) {
            String title = (String) titleField.get(art);
            artsByTitle.put(title.toLowerCase(Locale.ROOT), art);
            canonicalTitles.put(title.toLowerCase(Locale.ROOT), title);
        }
    }

    static NmsPaintingAccess create() throws ReflectiveOperationException {
        return new NmsPaintingAccess();
    }

    String canonicalTitle(String title) {
        return title == null ? null : canonicalTitles.get(title.trim().toLowerCase(Locale.ROOT));
    }

    boolean applyArt(Painting painting, String title) throws ReflectiveOperationException {
        Object art = artsByTitle.get(title.toLowerCase(Locale.ROOT));
        if (art == null) {
            throw new IllegalArgumentException("Unknown painting art: " + title);
        }

        Object handle = getHandle.invoke(painting);
        if (!entityPaintingClass.isInstance(handle)) {
            throw new IllegalStateException("Painting handle is a " + (handle == null ? "null" : handle.getClass().getName()));
        }

        Object originalArt = artField.get(handle);
        if (originalArt == art) {
            return true;
        }

        int direction = directionField.getInt(handle);

        artField.set(handle, art);
        setDirection.invoke(handle, direction);

        if ((boolean) fitsHere.invoke(handle)) {
            return true;
        }

        artField.set(handle, originalArt);
        setDirection.invoke(handle, direction);
        return false;
    }

    private static Field findSingleField(Class<?> owner, Class<?> type) throws NoSuchFieldException {
        Field found = null;
        for (Field field : owner.getDeclaredFields()) {
            if (field.getType() != type || Modifier.isStatic(field.getModifiers())) {
                continue;
            }
            if (found != null) {
                throw new NoSuchFieldException(owner.getName() + " has more than one " + type.getSimpleName() + " field");
            }
            found = field;
        }
        if (found == null) {
            throw new NoSuchFieldException(owner.getName() + " has no " + type.getSimpleName() + " field");
        }
        found.setAccessible(true);
        return found;
    }
}
