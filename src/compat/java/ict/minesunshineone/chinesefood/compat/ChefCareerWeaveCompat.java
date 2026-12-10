package ict.minesunshineone.chinesefood.compat;

import net.kaleidoscope.lib.compat.EntityClassResolver;
import net.momirealms.craftengine.libraries.bytebuddy.asm.AsmVisitorWrapper;
import net.momirealms.craftengine.libraries.bytebuddy.description.method.MethodDescription;
import net.momirealms.craftengine.libraries.bytebuddy.description.type.TypeDescription;
import net.momirealms.craftengine.libraries.bytebuddy.dynamic.DynamicType;
import net.momirealms.craftengine.libraries.bytebuddy.implementation.Implementation;
import net.momirealms.craftengine.libraries.bytebuddy.jar.asm.ClassWriter;
import net.momirealms.craftengine.libraries.bytebuddy.jar.asm.Label;
import net.momirealms.craftengine.libraries.bytebuddy.jar.asm.MethodVisitor;
import net.momirealms.craftengine.libraries.bytebuddy.pool.TypePool;

import static net.momirealms.craftengine.libraries.bytebuddy.jar.asm.Opcodes.AALOAD;
import static net.momirealms.craftengine.libraries.bytebuddy.jar.asm.Opcodes.ALOAD;
import static net.momirealms.craftengine.libraries.bytebuddy.jar.asm.Opcodes.ASM9;
import static net.momirealms.craftengine.libraries.bytebuddy.jar.asm.Opcodes.BIPUSH;
import static net.momirealms.craftengine.libraries.bytebuddy.jar.asm.Opcodes.CHECKCAST;
import static net.momirealms.craftengine.libraries.bytebuddy.jar.asm.Opcodes.DUP;
import static net.momirealms.craftengine.libraries.bytebuddy.jar.asm.Opcodes.GETSTATIC;
import static net.momirealms.craftengine.libraries.bytebuddy.jar.asm.Opcodes.GOTO;
import static net.momirealms.craftengine.libraries.bytebuddy.jar.asm.Opcodes.ICONST_0;
import static net.momirealms.craftengine.libraries.bytebuddy.jar.asm.Opcodes.ICONST_2;
import static net.momirealms.craftengine.libraries.bytebuddy.jar.asm.Opcodes.IFEQ;
import static net.momirealms.craftengine.libraries.bytebuddy.jar.asm.Opcodes.INSTANCEOF;
import static net.momirealms.craftengine.libraries.bytebuddy.jar.asm.Opcodes.INVOKEINTERFACE;
import static net.momirealms.craftengine.libraries.bytebuddy.jar.asm.Opcodes.INVOKESTATIC;
import static net.momirealms.craftengine.libraries.bytebuddy.jar.asm.Opcodes.INVOKEVIRTUAL;
import static net.momirealms.craftengine.libraries.bytebuddy.jar.asm.Opcodes.LAND;
import static net.momirealms.craftengine.libraries.bytebuddy.jar.asm.Opcodes.LCMP;
import static net.momirealms.craftengine.libraries.bytebuddy.jar.asm.Opcodes.LCONST_0;
import static net.momirealms.craftengine.libraries.bytebuddy.jar.asm.Opcodes.POP;
import static net.momirealms.craftengine.libraries.bytebuddy.jar.asm.Opcodes.POP2;
import static net.momirealms.craftengine.libraries.bytebuddy.matcher.ElementMatchers.hasDescriptor;
import static net.momirealms.craftengine.libraries.bytebuddy.matcher.ElementMatchers.named;

/** Skips only the immediate promotion and regeneration block; the native trade and XP orb remain intact. */
final class ChefCareerWeaveCompat implements AsmVisitorWrapper.ForDeclaredMethods.MethodVisitorWrapper {
    private static final String VILLAGER = EntityClassResolver.villager().getName().replace('.', '/');
    private static final String LEVEL_DESC = "(Lnet/minecraft/server/level/ServerLevel;)V";
    private static final String NOARG_DESC = "()V";
    private static final String TRADE = "(Lnet/minecraft/world/item/trading/MerchantOffer;)V";
    private static final String EFFECT = "(Lnet/minecraft/world/effect/MobEffectInstance;Lorg/bukkit/event/entity/EntityPotionEffectEvent$Cause;)Z";
    private static final String REGISTRY_INTERNAL = "net/kaleidoscope/lib/hook/NativeHookRegistry";

    private final int slot;

    private ChefCareerWeaveCompat(int slot) {
        this.slot = slot;
    }

    static DynamicType.Builder<?> apply(DynamicType.Builder<?> builder, int slot) {
        return builder.visit(new AsmVisitorWrapper.ForDeclaredMethods()
                .method(named("rewardTradeXp").and(hasDescriptor(TRADE)), new ChefCareerWeaveCompat(slot))
                .writerFlags(ClassWriter.COMPUTE_FRAMES | ClassWriter.COMPUTE_MAXS));
    }

    @Override
    public MethodVisitor wrap(TypeDescription type, MethodDescription method, MethodVisitor visitor,
                              Implementation.Context context, TypePool pool, int writerFlags, int readerFlags) {
        int boundSlot = this.slot;
        return new MethodVisitor(ASM9, visitor) {
            private final Label afterRegen = new Label();
            private int promotion;
            private int effect;
            private int discard;
            private int bonus;

            @Override
            public void visitMethodInsn(int opcode, String owner, String name, String descriptor, boolean itf) {
                if (owner.equals(VILLAGER) && name.equals("increaseMerchantCareer")) {
                    boolean takesLevel = descriptor.equals(LEVEL_DESC);
                    boolean noArg = descriptor.equals(NOARG_DESC);
                    if (opcode != INVOKEVIRTUAL || (!takesLevel && !noArg) || ++this.promotion != 1) {
                        throw new IllegalStateException("Native Chef promotion call changed: " + descriptor);
                    }
                    Label nativePath = new Label();
                    emitDefer(this.mv, boundSlot);
                    super.visitJumpInsn(IFEQ, nativePath);
                    super.visitInsn(takesLevel ? POP2 : POP);
                    super.visitJumpInsn(GOTO, this.afterRegen);
                    super.visitLabel(nativePath);
                }
                if (owner.equals(VILLAGER) && name.equals("addEffect")) {
                    if (opcode != INVOKEVIRTUAL || !descriptor.equals(EFFECT) || this.promotion != 1 || ++this.effect != 1) {
                        throw new IllegalStateException("Native Chef regeneration call changed");
                    }
                }
                super.visitMethodInsn(opcode, owner, name, descriptor, itf);
            }

            @Override
            public void visitInsn(int opcode) {
                super.visitInsn(opcode);
                if (this.effect == 1 && this.discard == 0 && opcode == POP) {
                    this.discard++;
                    super.visitLabel(this.afterRegen);
                }
            }

            @Override
            public void visitIincInsn(int variable, int value) {
                if (this.discard == 1 && value == 5) {
                    this.bonus++;
                }
                super.visitIincInsn(variable, value);
            }

            @Override
            public void visitEnd() {
                if (this.promotion != 1 || this.effect != 1 || this.discard != 1 || this.bonus != 1) {
                    throw new IllegalStateException("Native Chef promotion and XP bonus layout changed");
                }
                super.visitEnd();
            }
        };
    }

    private static void emitDefer(MethodVisitor v, int slot) {
        Label missing = new Label();
        Label inactive = new Label();
        Label done = new Label();
        v.visitFieldInsn(GETSTATIC, REGISTRY_INTERNAL, "activeMask", "J");
        v.visitLdcInsn(1L << slot);
        v.visitInsn(LAND);
        v.visitInsn(LCONST_0);
        v.visitInsn(LCMP);
        v.visitJumpInsn(IFEQ, inactive);
        v.visitIntInsn(BIPUSH, slot);
        v.visitMethodInsn(INVOKESTATIC, REGISTRY_INTERNAL, "getSlot", "(I)Ljava/lang/Object;", false);
        v.visitInsn(DUP);
        v.visitTypeInsn(INSTANCEOF, "[Ljava/lang/Object;");
        v.visitJumpInsn(IFEQ, missing);
        v.visitTypeInsn(CHECKCAST, "[Ljava/lang/Object;");
        v.visitInsn(ICONST_2);
        v.visitInsn(AALOAD);
        v.visitInsn(DUP);
        v.visitTypeInsn(INSTANCEOF, "java/util/function/Predicate");
        v.visitJumpInsn(IFEQ, missing);
        v.visitTypeInsn(CHECKCAST, "java/util/function/Predicate");
        v.visitVarInsn(ALOAD, 0);
        v.visitMethodInsn(INVOKEINTERFACE, "java/util/function/Predicate", "test", "(Ljava/lang/Object;)Z", true);
        v.visitJumpInsn(GOTO, done);
        v.visitLabel(missing);
        v.visitInsn(POP);
        v.visitLabel(inactive);
        v.visitInsn(ICONST_0);
        v.visitLabel(done);
    }
}
