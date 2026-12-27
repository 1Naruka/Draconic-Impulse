package com.draconicimpulse.entity.ai;

import com.draconicimpulse.compat.iaf.IafAmphithere;
import com.draconicimpulse.compat.iaf.IafCompat;
import com.draconicimpulse.entity.AerialKinematics;

import net.minecraft.util.Mth;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.ai.control.MoveControl;
import net.minecraft.world.phys.Vec3;

public final class SmoothFlyMoveControl extends MoveControl {
    private final TamableAnimal amp;
    private final AmphithereFlightGoal flightGoal;

    public SmoothFlyMoveControl(TamableAnimal amp, AmphithereFlightGoal flightGoal) {
        super(amp);
        this.amp = amp;
        this.flightGoal = flightGoal;
    }

    @Override
    public void tick() {
        IafAmphithere data = IafCompat.amphithere(amp);
        if (flightGoal.isWildFlight() || !data.iaf$canMove() || amp.getControllingPassenger() != null || data.iaf$isFallen()) {
            this.operation = Operation.WAIT;
            return;
        }
        if (this.operation != Operation.MOVE_TO) {
            return;
        }

        Vec3 target = new Vec3(this.wantedX, this.wantedY, this.wantedZ);
        double distSq = amp.position().distanceToSqr(target);
        if (distSq < 2.25D && amp.getTarget() == null) {
            this.operation = Operation.WAIT;
            amp.setDeltaMovement(amp.getDeltaMovement().scale(0.72D));
            return;
        }

        Vec3 steerTarget = AerialKinematics.avoidForwardObstacle(amp, target, 7.0D);
        double speed = Mth.clamp(0.32D + this.speedModifier * 0.22D, 0.30D, 0.58D);
        AerialKinematics.steerFlight(amp, steerTarget, speed, 0.28D, 6.5F, 0.18D);
    }
}
