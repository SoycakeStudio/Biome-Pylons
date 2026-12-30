package io.github.soycakes.biomepylons.compat;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;

import io.github.soycakes.biomepylons.BiomePylons;
import io.github.soycakes.biomepylons.PylonItem;
import mezz.jei.api.IModPlugin;
import mezz.jei.api.JeiPlugin;
import mezz.jei.api.ingredients.subtypes.ISubtypeInterpreter;
import mezz.jei.api.ingredients.subtypes.UidContext;
import mezz.jei.api.registration.ISubtypeRegistration;

/** Every type of pylon is an item of its own. */
@JeiPlugin
public class JeiCompat implements IModPlugin {

    @Override
    public ResourceLocation getPluginUid() {
        return BiomePylons.id("jei");
    }

    @Override
    public void registerItemSubtypes(ISubtypeRegistration registration) {
        registration.registerSubtypeInterpreter(BiomePylons.ITEM.get(), new ISubtypeInterpreter<>() {

            @Override
            public Object getSubtypeData(ItemStack stack, UidContext context) {
                return PylonItem.type(stack);
            }

            @Override
            public String getLegacyStringSubtypeInfo(ItemStack stack, UidContext context) {
                return PylonItem.type(stack).location().toString();
            }
        });
    }
}
