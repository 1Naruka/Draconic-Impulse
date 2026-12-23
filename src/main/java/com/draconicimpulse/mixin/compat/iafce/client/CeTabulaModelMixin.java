package com.draconicimpulse.mixin.compat.iafce.client;

import com.draconicimpulse.compat.iaf.ModelBoxAccess;
import com.draconicimpulse.compat.iaf.TabulaModelAccess;

import com.iafenvoy.uranus.client.model.TabulaModel;
import org.spongepowered.asm.mixin.Mixin;

import javax.annotation.Nullable;

@Mixin(TabulaModel.class)
public abstract class CeTabulaModelMixin implements TabulaModelAccess {
    @Override
    @Nullable
    public ModelBoxAccess di$getCube(String name) {
        return (ModelBoxAccess) (Object) ((TabulaModel<?>) (Object) this).getCube(name);
    }
}
