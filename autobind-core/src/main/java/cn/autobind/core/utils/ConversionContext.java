package cn.autobind.core.utils;

import cn.autobind.core.exception.ConvertException;

import java.util.IdentityHashMap;

/**
 * 转换上下文：跟踪当前线程嵌套转换的递归路径（按对象引用身份）。
 *
 * <p>嵌套 bean/Map 转换（JavaBeanConverter）在进入时对源对象做标记，
 * 若源对象已在当前递归路径上（自引用或 A↔B 环），抛出 {@link ConvertException}
 * 而非无限递归导致 {@link StackOverflowError}。</p>
 *
 * <p>共享引用（非环）不受影响：同一对象被多个字段顺序引用时，
 * 前一次转换完成后 exit 清除标记，后续 enter 不冲突；仅真正的递归嵌套环被检测。</p>
 *
 * <p>线程隔离：ThreadLocal 按线程持有独立路径，并发转换互不干扰；
 * enter/exit 必须配对（finally），避免残留标记污染后续转换。</p>
 *
 * @author houqq
 */
public final class ConversionContext {

    private static final ThreadLocal<IdentityHashMap<Object, Boolean>> VISITING =
            ThreadLocal.withInitial(IdentityHashMap::new);

    private ConversionContext() {
    }

    /**
     * 进入嵌套转换：源对象已在当前递归路径上则抛出 ConvertException。
     *
     * @param source 当前嵌套转换的源对象（按引用身份判断）
     * @throws ConvertException 检测到循环引用时抛出
     */
    public static void enter(Object source) {
        if (source == null) {
            return;
        }
        if (VISITING.get().put(source, Boolean.TRUE) != null) {
            // 回滚标记（enter 失败不应留下状态），再抛出明确异常
            VISITING.get().remove(source);
            throw new ConvertException("circular reference detected: "
                    + source.getClass().getName() + " (self-reference or A<->B cycle in nested conversion)");
        }
    }

    /**
     * 退出嵌套转换：清除源对象的递归路径标记（与 enter 配对，finally 中调用）。
     *
     * @param source 当前嵌套转换的源对象
     */
    public static void exit(Object source) {
        if (source != null) {
            VISITING.get().remove(source);
        }
    }
}
