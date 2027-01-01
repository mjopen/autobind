package cn.autobind.core.validator;

import java.util.ServiceLoader;

/**
 * {@link ConditionEvaluator} 实现持有者：ServiceLoader 懒加载首个可用实现。
 * core 不绑定具体表达式引擎，实现（如 autobind-validation-spel）由使用方引入。
 *
 * @author houqq
 */
final class ConditionEvaluators {

    private static volatile ConditionEvaluator evaluator;

    private ConditionEvaluators() {
    }

    /**
     * 获取首个 {@link ConditionEvaluator} 实现，无实现时返回 null
     * （调用方据此给出"需要表达式引擎模块"的明确提示，而非静默跳过校验）
     */
    static ConditionEvaluator getEvaluator() {
        if (evaluator == null) {
            synchronized (ConditionEvaluators.class) {
                if (evaluator == null) {
                    ConditionEvaluator found = null;
                    for (ConditionEvaluator impl : ServiceLoader.load(ConditionEvaluator.class)) {
                        found = impl;
                        break;
                    }
                    evaluator = found;
                }
            }
        }
        return evaluator;
    }
}
