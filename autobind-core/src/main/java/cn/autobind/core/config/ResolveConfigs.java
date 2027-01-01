package cn.autobind.core.config;

import cn.autobind.core.bean.BeanField;
import cn.autobind.core.ResolveConfig;
import cn.autobind.core.utils.StringUtils;

import java.lang.annotation.Annotation;

/**
 * @author houqq
 * @version 1.0.0
 * @description
 * @date 2026/03/30
 */
public class ResolveConfigs {

    public static AutoBindResolveConfig defaultConfig() {
        return new AutoBindFieldResolveConfig();
    }

    /**
     * 合并全局配置与字段注解，生成字段级 ResolveConfig。
     *
     * <p>合并语义为<b>非哨兵值才覆盖</b>：字段有 AutoBind 系注解时，注解显式设置的属性
     * （dateFormat 非空、scale &ge; 0、charset 非空、decimalFormat/defaultValue 非空等）覆盖全局配置；
     * 注解默认值（scale=-1、dateFormat=""、charset="" 等哨兵值）视为"未设置"，保留全局配置。
     * roundingMode 保持无条件覆盖（枚举无法用哨兵标记未设置，HALF_UP 为最常用默认值）。
     * 字段无注解或注解非 AutoBind 系时，走纯全局配置的副本。</p>
     *
     * @param resolveConfig 全局配置（不可为 null）
     * @param beanField     字段信息（不可为 null）
     * @return 合并后的字段级配置
     */
    public static ResolveConfig create(ResolveConfig resolveConfig, BeanField beanField) {
        if (beanField == null || resolveConfig == null) {
            throw new IllegalArgumentException("beanField and resolveConfig must not be null");
        }
        // 扩展点优先：外部模块注册的注解专属配置合并（如 integrations 的 @AutoBindExcelField）；
        // 无命中回退默认 @AutoBindField 合并路径，core 单独使用时行为不变
        ResolveConfig merged = BeanFieldConfigMergerRegistry.mergeIfSupported(resolveConfig, beanField);
        if (merged != null) {
            return merged;
        }
        Object fieldAnnotation = beanField.getFieldAnnotation();
        if (!(fieldAnnotation instanceof Annotation)) {
            return new AutoBindFieldResolveConfig(resolveConfig);
        }
        try {
            Annotation annotation = (Annotation) fieldAnnotation;
            String annotationSimpleName = annotation.annotationType().getSimpleName();
            if (StringUtils.isNullOrEmpty(annotationSimpleName) || !annotationSimpleName.startsWith("AutoBind")) {
                return new AutoBindFieldResolveConfig(resolveConfig);
            }
            ResolveConfig config = new AutoBindFieldResolveConfig(resolveConfig);
            return config.merge(beanField);
        } catch (Exception e) {
            throw new IllegalStateException("Could not create resolve config", e);
        }
    }

}
