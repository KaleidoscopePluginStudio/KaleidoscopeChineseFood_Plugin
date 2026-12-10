package ict.minesunshineone.chinesefood.compat;

import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import java.lang.reflect.Method;
import net.kaleidoscope.lib.compat.EntityClassResolver;
import net.minecraft.core.Holder;
import net.minecraft.server.level.ServerLevel;

/**
 * Abstracts VillagerData / VillagerDataHolder / Villager API differences across MC 1.21.1-26.3:
 * - 1.21.1-1.21.4: VillagerData.getProfession()/setProfession(VillagerProfession)/getLevel(),
 *   Villager.increaseMerchantCareer() (0-arg)
 * - 1.21.5-26.3:   VillagerData.profession()/withProfession(Holder)/level(),
 *   Villager.increaseMerchantCareer(ServerLevel) (1-arg)
 */
final class VillagerDataCompat {
    private static final Class<?> VILLAGER_CLASS = EntityClassResolver.villager();
    private static final Class<?> DATA_CLASS = EntityClassResolver.villagerData();
    private static final Class<?> HOLDER_IFACE = EntityClassResolver.resolve(
            "net.minecraft.world.entity.npc.villager.VillagerDataHolder",
            "net.minecraft.world.entity.npc.VillagerDataHolder");

    private static final boolean HOLDER_BASED_PROFESSION;
    private static final MethodHandle GET_VILLAGER_DATA;
    private static final MethodHandle READ_PROFESSION;
    private static final MethodHandle WITH_PROFESSION;
    private static final MethodHandle READ_LEVEL;
    private static final MethodHandle CAN_LEVEL_UP;
    private static final MethodHandle MAX_XP_PER_LEVEL;
    private static final MethodHandle GET_XP;
    private static final MethodHandle IS_TRADING;
    private static final MethodHandle GET_TRADING_PLAYER;
    private static final MethodHandle GET_OFFERS;
    private static final MethodHandle SHOW_PROGRESS_BAR;
    private static final MethodHandle CAN_RESTOCK;
    private static final MethodHandle INCREASE_CAREER;
    private static final boolean INCREASE_CAREER_TAKES_LEVEL;

    static {
        try {
            MethodHandles.Lookup lookup = MethodHandles.publicLookup();
            GET_VILLAGER_DATA = lookup.findVirtual(HOLDER_IFACE, "getVillagerData",
                    MethodType.methodType(DATA_CLASS)).asType(MethodType.methodType(Object.class, Object.class));

            Method profMethod = findMethod(DATA_CLASS, "profession", "getProfession");
            HOLDER_BASED_PROFESSION = Holder.class.isAssignableFrom(profMethod.getReturnType());
            READ_PROFESSION = lookup.unreflect(profMethod).asType(MethodType.methodType(Object.class, Object.class));

            Method withProf = HOLDER_BASED_PROFESSION
                    ? DATA_CLASS.getMethod("withProfession", Holder.class)
                    : DATA_CLASS.getMethod("setProfession", EntityClassResolver.villagerProfession());
            WITH_PROFESSION = lookup.unreflect(withProf).asType(MethodType.methodType(Object.class, Object.class, Object.class));

            Method levelMethod = findMethod(DATA_CLASS, "level", "getLevel");
            READ_LEVEL = lookup.unreflect(levelMethod).asType(MethodType.methodType(int.class, Object.class));

            CAN_LEVEL_UP = lookup.findStatic(DATA_CLASS, "canLevelUp", MethodType.methodType(boolean.class, int.class));
            MAX_XP_PER_LEVEL = lookup.findStatic(DATA_CLASS, "getMaxXpPerLevel", MethodType.methodType(int.class, int.class));

            GET_XP = lookup.unreflect(VILLAGER_CLASS.getMethod("getVillagerXp"))
                    .asType(MethodType.methodType(int.class, Object.class));
            IS_TRADING = lookup.unreflect(VILLAGER_CLASS.getMethod("isTrading"))
                    .asType(MethodType.methodType(boolean.class, Object.class));
            GET_TRADING_PLAYER = lookup.unreflect(VILLAGER_CLASS.getMethod("getTradingPlayer"))
                    .asType(MethodType.methodType(Object.class, Object.class));
            GET_OFFERS = lookup.unreflect(VILLAGER_CLASS.getMethod("getOffers"))
                    .asType(MethodType.methodType(Object.class, Object.class));
            SHOW_PROGRESS_BAR = lookup.unreflect(VILLAGER_CLASS.getMethod("showProgressBar"))
                    .asType(MethodType.methodType(boolean.class, Object.class));
            CAN_RESTOCK = lookup.unreflect(VILLAGER_CLASS.getMethod("canRestock"))
                    .asType(MethodType.methodType(boolean.class, Object.class));

            Method careerWithLevel = null;
            try {
                careerWithLevel = VILLAGER_CLASS.getDeclaredMethod("increaseMerchantCareer", ServerLevel.class);
            } catch (NoSuchMethodException ignored) {
                // 1.21.1-1.21.4 uses 0-arg increaseMerchantCareer()
            }
            if (careerWithLevel != null) {
                careerWithLevel.setAccessible(true);
                INCREASE_CAREER = MethodHandles.lookup().unreflect(careerWithLevel)
                        .asType(MethodType.methodType(void.class, Object.class, Object.class));
                INCREASE_CAREER_TAKES_LEVEL = true;
            } else {
                Method careerNoArg = VILLAGER_CLASS.getDeclaredMethod("increaseMerchantCareer");
                careerNoArg.setAccessible(true);
                INCREASE_CAREER = MethodHandles.lookup().unreflect(careerNoArg)
                        .asType(MethodType.methodType(void.class, Object.class));
                INCREASE_CAREER_TAKES_LEVEL = false;
            }
        } catch (ReflectiveOperationException error) {
            throw new ExceptionInInitializerError(error);
        }
    }

    private VillagerDataCompat() { }

    private static Method findMethod(Class<?> type, String... names) throws NoSuchMethodException {
        for (String name : names) {
            try {
                return type.getMethod(name);
            } catch (NoSuchMethodException ignored) {
                // try next
            }
        }
        throw new NoSuchMethodException("None of " + String.join("/", names) + " found on " + type.getName());
    }

    static Class<?> villagerClass() {
        return VILLAGER_CLASS;
    }

    static Class<?> dataClass() {
        return DATA_CLASS;
    }

    static Class<?> holderInterface() {
        return HOLDER_IFACE;
    }

    static boolean isVillager(Object obj) {
        return VILLAGER_CLASS.isInstance(obj);
    }

    static boolean isDataHolder(Object obj) {
        return HOLDER_IFACE.isInstance(obj);
    }

    static boolean isVillagerData(Object obj) {
        return DATA_CLASS.isInstance(obj);
    }

    static Object getVillagerData(Object holder) {
        try {
            return GET_VILLAGER_DATA.invokeExact(holder);
        } catch (Throwable error) {
            throw new IllegalStateException("Cannot read VillagerData", error);
        }
    }

    static Object professionValue(Object villagerData) {
        if (villagerData == null) {
            return null;
        }
        try {
            Object raw = READ_PROFESSION.invokeExact(villagerData);
            return raw instanceof Holder<?> holder ? holder.value() : raw;
        } catch (Throwable error) {
            throw new IllegalStateException("Cannot read villager profession", error);
        }
    }

    static Object withProfession(Object villagerData, Holder<?> targetHolder) {
        try {
            Object arg = HOLDER_BASED_PROFESSION ? targetHolder : targetHolder.value();
            return WITH_PROFESSION.invokeExact(villagerData, arg);
        } catch (Throwable error) {
            throw new IllegalStateException("Cannot replace villager profession", error);
        }
    }

    static int level(Object villagerData) {
        try {
            return (int) READ_LEVEL.invokeExact(villagerData);
        } catch (Throwable error) {
            throw new IllegalStateException("Cannot read villager level", error);
        }
    }

    static boolean canLevelUp(int rank) {
        try {
            return (boolean) CAN_LEVEL_UP.invokeExact(rank);
        } catch (Throwable error) {
            throw new IllegalStateException("Cannot check canLevelUp", error);
        }
    }

    static int maxXpPerLevel(int rank) {
        try {
            return (int) MAX_XP_PER_LEVEL.invokeExact(rank);
        } catch (Throwable error) {
            throw new IllegalStateException("Cannot read maxXpPerLevel", error);
        }
    }

    static int villagerXp(Object villager) {
        try {
            return (int) GET_XP.invokeExact(villager);
        } catch (Throwable error) {
            throw new IllegalStateException("Cannot read villagerXp", error);
        }
    }

    static boolean isTrading(Object villager) {
        try {
            return (boolean) IS_TRADING.invokeExact(villager);
        } catch (Throwable error) {
            throw new IllegalStateException("Cannot check isTrading", error);
        }
    }

    static Object tradingPlayer(Object villager) {
        try {
            return GET_TRADING_PLAYER.invokeExact(villager);
        } catch (Throwable error) {
            throw new IllegalStateException("Cannot read tradingPlayer", error);
        }
    }

    static Object offers(Object villager) {
        try {
            return GET_OFFERS.invokeExact(villager);
        } catch (Throwable error) {
            throw new IllegalStateException("Cannot read offers", error);
        }
    }

    static boolean showProgressBar(Object villager) {
        try {
            return (boolean) SHOW_PROGRESS_BAR.invokeExact(villager);
        } catch (Throwable error) {
            throw new IllegalStateException("Cannot read showProgressBar", error);
        }
    }

    static boolean canRestock(Object villager) {
        try {
            return (boolean) CAN_RESTOCK.invokeExact(villager);
        } catch (Throwable error) {
            throw new IllegalStateException("Cannot read canRestock", error);
        }
    }

    static void increaseMerchantCareer(Object villager, ServerLevel world) {
        try {
            if (INCREASE_CAREER_TAKES_LEVEL) {
                INCREASE_CAREER.invokeExact(villager, (Object) world);
            } else {
                INCREASE_CAREER.invokeExact(villager);
            }
        } catch (Throwable error) {
            throw new IllegalStateException("Cannot increase merchant career", error);
        }
    }
}
