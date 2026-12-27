package com.draconicimpulse.entity;

import com.draconicimpulse.compat.irons.spell.SpellVfx;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;
import net.minecraftforge.entity.IEntityAdditionalSpawnData;
import net.minecraftforge.network.NetworkHooks;

public abstract class DragonSpellEntity extends Entity implements IEntityAdditionalSpawnData {
    public static final int ELEMENT_FIRE = 0;
    public static final int ELEMENT_ICE = 1;
    public static final int ELEMENT_LIGHTNING = 2;

    protected DragonSpellEntity(EntityType<? extends DragonSpellEntity> type, Level level) {
        super(type, level);
        noPhysics = true;
        setNoGravity(true);
        noCulling = true;
    }

    public abstract int getElement();

    public abstract int getDuration();

    @Override
    public void tick() {
        super.tick();
        xo = getX();
        yo = getY();
        zo = getZ();
    }

    protected final void finishTick(boolean trail) {
        if (level().isClientSide) {
            SpellVfx.tickParticles(this, trail);
        } else if (tickCount >= getDuration()) {
            discard();
        }
    }

    @Override
    public Packet<ClientGamePacketListener> getAddEntityPacket() {
        return NetworkHooks.getEntitySpawningPacket(this);
    }

    @Override
    public void writeSpawnData(FriendlyByteBuf buf) {
        buf.writeVarInt(tickCount);
    }

    @Override
    public void readSpawnData(FriendlyByteBuf buf) {
        tickCount = buf.readVarInt();
    }
}
