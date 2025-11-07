package com.Ft.method_debuglogger.mixins;

import com.Ft.method_debuglogger.util.ReportGenerator;
import net.minecraft.core.BlockPos;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(targets = "net.minecraft.world.level.chunk.LevelChunk$BoundTickingBlockEntity")
public class BoundTickingBlockEntityGetPosTracerMixin {

    @Inject(
            method = "getPos",
            at = @At("RETURN")
    )
    private void onGetPosCalled(CallbackInfoReturnable<BlockPos> cir) {

        StackTraceElement[] relatedStacks = Thread.currentThread().getStackTrace();

        if (relatedStacks.length != 0) {
            for (int i = 0; i < relatedStacks.length; i++) {
                System.out.println(relatedStacks[i]);
            }
            System.out.println("========================================================");
        }


        BlockPos pos = cir.getReturnValue();
        if (pos != null) {
            ReportGenerator.recordCall(pos);
        }
    }
}