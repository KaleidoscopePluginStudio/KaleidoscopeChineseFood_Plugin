package ict.minesunshineone.chinesefood.recipe;

import net.momirealms.craftengine.libraries.bytebuddy.asm.AsmVisitorWrapper;
import net.momirealms.craftengine.libraries.bytebuddy.description.method.MethodDescription;
import net.momirealms.craftengine.libraries.bytebuddy.description.type.TypeDescription;
import net.momirealms.craftengine.libraries.bytebuddy.dynamic.DynamicType;
import net.momirealms.craftengine.libraries.bytebuddy.implementation.Implementation;
import net.momirealms.craftengine.libraries.bytebuddy.jar.asm.ClassWriter;
import net.momirealms.craftengine.libraries.bytebuddy.jar.asm.Label;
import net.momirealms.craftengine.libraries.bytebuddy.jar.asm.MethodVisitor;
import net.momirealms.craftengine.libraries.bytebuddy.pool.TypePool;

import static net.momirealms.craftengine.libraries.bytebuddy.jar.asm.Opcodes.*;
import static net.momirealms.craftengine.libraries.bytebuddy.matcher.ElementMatchers.*;

/** Skips only the immediate promotion and regeneration block; the native trade and XP orb remain intact. */
final class ChefCareerWeave implements AsmVisitorWrapper.ForDeclaredMethods.MethodVisitorWrapper {
    private static final String VILLAGER = "net/minecraft/world/entity/npc/villager/Villager";
    private static final String LEVEL = "Lnet/minecraft/server/level/ServerLevel;";
    private static final String TRADE = "(Lnet/minecraft/world/item/trading/MerchantOffer;)V";
    private static final String EFFECT = "(Lnet/minecraft/world/effect/MobEffectInstance;Lorg/bukkit/event/entity/EntityPotionEffectEvent$Cause;)Z";

    static DynamicType.Builder<?> apply(DynamicType.Builder<?> builder) {
        return builder.visit(new AsmVisitorWrapper.ForDeclaredMethods()
                .method(named("rewardTradeXp").and(hasDescriptor(TRADE)), new ChefCareerWeave())
                .writerFlags(ClassWriter.COMPUTE_FRAMES | ClassWriter.COMPUTE_MAXS));
    }

    @Override public MethodVisitor wrap(TypeDescription type, MethodDescription method, MethodVisitor visitor,
                                       Implementation.Context context, TypePool pool, int writerFlags, int readerFlags) {
        return new MethodVisitor(ASM9, visitor) {
            private final Label afterRegen = new Label();
            private int promotion, effect, discard, bonus;

            @Override public void visitMethodInsn(int opcode, String owner, String name, String descriptor, boolean itf) {
                if (owner.equals(VILLAGER) && name.equals("increaseMerchantCareer")) {
                    if (opcode != INVOKEVIRTUAL || !descriptor.equals("(" + LEVEL + ")V") || ++promotion != 1)
                        throw new IllegalStateException("Native Chef promotion call changed");
                    var nativePath = new Label();
                    emitDefer(mv);
                    // The original receiver and level are still on the stack.
                    super.visitJumpInsn(IFEQ, nativePath);
                    super.visitInsn(POP2);
                    super.visitJumpInsn(GOTO, afterRegen);
                    super.visitLabel(nativePath);
                }
                if (owner.equals(VILLAGER) && name.equals("addEffect")) {
                    if (opcode != INVOKEVIRTUAL || !descriptor.equals(EFFECT) || promotion != 1 || ++effect != 1)
                        throw new IllegalStateException("Native Chef regeneration call changed");
                }
                super.visitMethodInsn(opcode, owner, name, descriptor, itf);
            }

            @Override public void visitInsn(int opcode) {
                super.visitInsn(opcode);
                if (effect == 1 && discard == 0 && opcode == POP) {
                    discard++;
                    super.visitLabel(afterRegen);
                }
            }

            @Override public void visitIincInsn(int variable, int value) {
                if (discard == 1 && value == 5) bonus++;
                super.visitIincInsn(variable, value);
            }

            @Override public void visitEnd() {
                if (promotion != 1 || effect != 1 || discard != 1 || bonus != 1)
                    throw new IllegalStateException("Native Chef promotion and XP bonus layout changed");
                super.visitEnd();
            }
        };
    }

    private static void emitDefer(MethodVisitor v) {
        var missing = new Label();
        var done = new Label();
        v.visitMethodInsn(INVOKESTATIC, "org/bukkit/Bukkit", "getPluginManager", "()Lorg/bukkit/plugin/PluginManager;", false);
        v.visitLdcInsn("KaleidoscopeChineseFoodPlugin");
        v.visitMethodInsn(INVOKEINTERFACE, "org/bukkit/plugin/PluginManager", "getPlugin", "(Ljava/lang/String;)Lorg/bukkit/plugin/Plugin;", true);
        v.visitInsn(DUP);
        v.visitTypeInsn(INSTANCEOF, "java/util/function/Function");
        v.visitJumpInsn(IFEQ, missing);
        v.visitTypeInsn(CHECKCAST, "java/util/function/Function");
        v.visitLdcInsn("ictChefCareerDefer");
        v.visitMethodInsn(INVOKEINTERFACE, "java/util/function/Function", "apply", "(Ljava/lang/Object;)Ljava/lang/Object;", true);
        v.visitInsn(DUP);
        v.visitTypeInsn(INSTANCEOF, "java/util/function/Predicate");
        v.visitJumpInsn(IFEQ, missing);
        v.visitTypeInsn(CHECKCAST, "java/util/function/Predicate");
        v.visitVarInsn(ALOAD, 0);
        v.visitMethodInsn(INVOKEINTERFACE, "java/util/function/Predicate", "test", "(Ljava/lang/Object;)Z", true);
        v.visitJumpInsn(GOTO, done);
        v.visitLabel(missing);
        v.visitInsn(POP);
        v.visitInsn(ICONST_0);
        v.visitLabel(done);
    }
}
