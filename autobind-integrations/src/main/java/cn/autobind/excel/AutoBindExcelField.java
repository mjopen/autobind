package cn.autobind.excel;

import java.lang.annotation.*;
import java.math.RoundingMode;

/**
 * @author houqq
 * @version 1.0.0
 * @description
 * @date 2026/03/27
 */
@Target({ElementType.FIELD})
@Retention(RetentionPolicy.RUNTIME)
@Inherited
@Documented
public @interface AutoBindExcelField {

    // Excel 列名（标题行）
    String excelName() default "";

    // 数据格式（如日期、数字）
    String dateFormat() default "";

    String decimalFormat() default "";

    String defaultValue() default "";

    /**
     * el表达式校验
     */
    String condition() default "";

    /**
     * 当校验失败时，返回的error msg
     */
    String errorMsg() default "";

    boolean ignore() default false;

    /**
     * 数值保留小数位数。-1 表示未设置（合并时不覆盖全局配置），0 为合法值（不保留小数）
     */
    int scale() default -1;

    /**
     * 精确模式
     */
    RoundingMode roundingMode() default RoundingMode.HALF_UP;

    /**
     *  默认使用该字段自定义converter,其次用内部converter
     */
    Class<?> customConverter() default Void.class;

    /**
     * 字符集编码格式。空串表示未设置（合并时不覆盖全局配置）
     */
    String charset() default "";
}
