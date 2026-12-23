package com.draconicimpulse.mixin.compat.iaf.client;

import com.draconicimpulse.compat.iaf.ModelBoxAccess;
import com.draconicimpulse.compat.iaf.TabulaModelAccess;

import com.github.alexthe666.citadel.client.model.TabulaModel;
import org.spongepowered.asm.mixin.Mixin;

import javax.annotation.Nullable;

@Mixin(TabulaModel.class)
public abstract class TabulaModelMixin implements TabulaModelAccess {
    @Override
    @Nullable
    public ModelBoxAccess di$getCube(String name) {
        return (ModelBoxAccess) (Object) ((TabulaModel) (Object) this).getCube(name);
    }
}
