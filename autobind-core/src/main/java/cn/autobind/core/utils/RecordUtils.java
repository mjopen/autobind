package cn.autobind.core.utils;

import java.lang.reflect.Constructor;
import java.lang.reflect.Method;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * record 反射工具：在 JDK 8 基线下通过反射访问 record API（JDK 14+），
 * 不直接 import java.lang.Record / java.lang.reflect.RecordComponent，
 * 使 core 在 JDK 8 上加载时正常降级（isRecord 返回 false），在 JDK 16+ 上支持 record。
 *
 * <p>提供 record 判定、component 元数据（名称/类型/访问器）、规范构造器定位。
 * component 顺序严格采用 getRecordComponents() 返回的声明顺序。</p>
 *
 * @author houqq
 */
public final class RecordUtils {

    private static final Method IS_RECORD;
    private static final Method GET_RECORD_COMPONENTS;
    private static final Method COMPONENT_GET_NAME;
    private static final Method COMPONENT_GET_TYPE;
    private static final Method COMPONENT_GET_ACCESSOR;
    private static final boolean RECORD_API_AVAILABLE;

    static {
        Method isRecord = null;
        Method getComponents = null;
        Method getName = null;
        Method getType = null;
        Method getAccessor = null;
        boolean available = false;
        try {
            isRecord = Class.class.getMethod("isRecord");
            getComponents = Class.class.getMethod("getRecordComponents");
            Class<?> componentClass = Class.forName("java.lang.reflect.RecordComponent");
            getName = componentClass.getMethod("getName");
            getType = componentClass.getMethod("getType");
            getAccessor = componentClass.getMethod("getAccessor");
            available = true;
        } catch (Throwable ignored) {
            // JDK 8：record API 不存在，降级为不支持 record
        }
        IS_RECORD = isRecord;
        GET_RECORD_COMPONENTS = getComponents;
        COMPONENT_GET_NAME = getName;
        COMPONENT_GET_TYPE = getType;
        COMPONENT_GET_ACCESSOR = getAccessor;
        RECORD_API_AVAILABLE = available;
    }

    /**
     * record component 元数据：名称、类型、读访问器（name() 方法）
     */
    public static final class RecordComponentInfo {
        public final String name;
        public final Class<?> type;
        public final Method accessor;

        RecordComponentInfo(String name, Class<?> type, Method accessor) {
            this.name = name;
            this.type = type;
            this.accessor = accessor;
        }
    }

    /**
     * record 类描述：component 元数据（声明顺序）+ 规范构造器。
     * 每个 record class 缓存一份，避免重复反射。
     */
    public static final class RecordDescriptor {
        public final Class<?> recordClass;
        public final RecordComponentInfo[] components;
        public final Constructor<?> canonicalConstructor;

        RecordDescriptor(Class<?> recordClass, RecordComponentInfo[] components, Constructor<?> canonicalConstructor) {
            this.recordClass = recordClass;
            this.components = components;
            this.canonicalConstructor = canonicalConstructor;
        }
    }

    private static final Map<Class<?>, RecordDescriptor> DESCRIPTOR_CACHE = new ConcurrentHashMap<>();

    private RecordUtils() {
    }

    /**
     * record component 缺失值默认：primitive 零值、引用 null
     * （record 无"已存在对象保留 JVM 默认值"语义，构造器注入需显式补参）
     */
    public static Object defaultComponentValue(Class<?> type) {
        if (!type.isPrimitive()) {
            return null;
        }
        if (type == boolean.class) {
            return false;
        } else if (type == char.class) {
            return '\0';
        } else if (type == byte.class) {
            return (byte) 0;
        } else if (type == short.class) {
            return (short) 0;
        } else if (type == int.class) {
            return 0;
        } else if (type == long.class) {
            return 0L;
        } else if (type == float.class) {
            return 0f;
        } else if (type == double.class) {
            return 0d;
        }
        return null;
    }

    /**
     * 判定类是否为 record（JDK 8 上恒返回 false）
     */
    public static boolean isRecord(Class<?> clazz) {
        if (!RECORD_API_AVAILABLE || clazz == null) {
            return false;
        }
        try {
            return (Boolean) IS_RECORD.invoke(clazz);
        } catch (Throwable e) {
            return false;
        }
    }

    /**
     * 获取 record 的完整描述（component 元数据 + 规范构造器），按类缓存。
     * 非 record 或 API 不可用时返回 null。
     */
    public static RecordDescriptor getDescriptor(Class<?> recordClass) {
        if (!isRecord(recordClass)) {
            return null;
        }
        return DESCRIPTOR_CACHE.computeIfAbsent(recordClass, RecordUtils::buildDescriptor);
    }

    private static RecordDescriptor buildDescriptor(Class<?> recordClass) {
        try {
            Object[] components = (Object[]) GET_RECORD_COMPONENTS.invoke(recordClass);
            int length = components == null ? 0 : components.length;
            RecordComponentInfo[] infos = new RecordComponentInfo[length];
            Class<?>[] componentTypes = new Class<?>[length];
            for (int i = 0; i < length; i++) {
                Object component = components[i];
                String name = (String) COMPONENT_GET_NAME.invoke(component);
                Class<?> type = (Class<?>) COMPONENT_GET_TYPE.invoke(component);
                Method accessor = (Method) COMPONENT_GET_ACCESSOR.invoke(component);
                infos[i] = new RecordComponentInfo(name, type, accessor);
                componentTypes[i] = type;
            }
            Constructor<?> constructor = recordClass.getDeclaredConstructor(componentTypes);
            constructor.setAccessible(true);
            return new RecordDescriptor(recordClass, infos, constructor);
        } catch (Throwable e) {
            throw new IllegalStateException("failed to read record components for " + recordClass.getName(), e);
        }
    }
}
