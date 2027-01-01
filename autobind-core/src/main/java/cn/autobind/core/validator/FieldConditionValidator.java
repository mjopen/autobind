package cn.autobind.core.validator;

import cn.autobind.core.bean.BeanField;
import cn.autobind.core.utils.StringUtils;

/**
 * 字段条件校验器：通过 {@link ConditionEvaluator} SPI 对字段 condition 表达式求值，
 * core 不绑定具体表达式引擎（SpEL 实现由 autobind-validation-spel 模块提供）。
 *
 * <p>无 {@link ConditionEvaluator} 实现时，condition 非空的字段会收集明确错误
 * （提示需要表达式引擎模块），而非静默跳过校验。</p>
 *
 * @author jackhou1987
 * @version 1.0
 * @date 11/1/2026 下午2:44
 */
public class FieldConditionValidator implements Validator {

    private final Object target;

    private final BeanField beanField;

    private final ConditionEvaluator evaluator;

    public FieldConditionValidator(Object target, BeanField beanField) {
        if (target == null || beanField == null) {
            throw new IllegalArgumentException("target or beanField is null");
        }
        this.target = target;
        this.beanField = beanField;
        this.evaluator = ConditionEvaluators.getEvaluator();
    }

    @Override
    public void validate(Object object, ValidationErrors errors) {
        if (beanField.getCondition() == null || beanField.getCondition().isEmpty()) {
            return;
        }
        Condition condition = beanField.getCondition();
        if (evaluator == null) {
            errors.collectError(beanField.getFieldName(), beanField.getFieldName()
                    + ".condition validation requires a ConditionEvaluator implementation (e.g. autobind-validation-spel)");
            return;
        }
        try {
            if (!evaluator.evaluate(condition.getCondition(), target)) {
                if (!StringUtils.isNullOrEmpty(condition.getErrorMsg())) {
                    errors.collectError(beanField.getFieldName(), beanField.getFieldName() + "." + condition.getErrorMsg());
                } else {
                    errors.collectError(beanField.getFieldName(), beanField.getFieldName() + ".bind error");
                }
            }
        } catch (Exception e) {
            errors.collectError(beanField.getFieldName(), beanField.getFieldName() + "." + e.getMessage());
        }
    }
}
