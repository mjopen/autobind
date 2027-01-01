/**
 *
 */
package cn.autobind.core.converter.resolvable;

import java.util.Map;

import cn.autobind.core.*;
import cn.autobind.core.converter.AbstractResolvableConverter;
import cn.autobind.core.mapper.BeanMapper;
import cn.autobind.core.mapper.BeanMappers;
import cn.autobind.core.result.DefaultResult;
import cn.autobind.core.result.Result;
import cn.autobind.core.utils.CastUtils;
import cn.autobind.core.utils.ConversionContext;
import cn.autobind.core.utils.RecordUtils;
import cn.autobind.core.utils.TypeUtils;

/**
 * @ClassName: JavaBeanConverter
 * @Description: TODO
 * @author houqq
 * @date: 2025年6月16日
 *
 */
public class JavaBeanConverter extends AbstractResolvableConverter {

    public static JavaBeanConverter instance = new JavaBeanConverter();

    private JavaBeanConverter() {
    }

    @Override
    protected <T> Result<T> doConvert(Object source, TypeInfo targetType, ResolveConfig config) {
        if (!TypeUtils.isJavaBeanClass(targetType.resolve())) {
            return DefaultResult.errorResult("object can not be null");
        }
        if (source == null) {
            try {
                if (RecordUtils.isRecord(targetType.resolve())) {
                    // record：null source 用全默认参数调规范构造器（对齐普通 bean 空实例语义）
                    RecordUtils.RecordDescriptor descriptor = RecordUtils.getDescriptor(targetType.resolve());
                    Object[] args = new Object[descriptor.components.length];
                    for (int i = 0; i < descriptor.components.length; i++) {
                        args[i] = RecordUtils.defaultComponentValue(descriptor.components[i].type);
                    }
                    return DefaultResult.successResult(CastUtils.castSafe(descriptor.canonicalConstructor.newInstance(args)));
                }
                return DefaultResult.successResult(CastUtils.castSafe(targetType.resolve().newInstance()));
            } catch (Exception e) {
                return DefaultResult.errorResult("create intance error");
            }
        }
        if (!TypeUtils.isMapClass(source.getClass()) && !TypeUtils.isJavaBeanClass(source.getClass())) {
            return DefaultResult.errorResult("object can not be null");
        }
        BeanMapper<T> mapper = BeanMappers.getMapper(source.getClass(), targetType, config);
        Result<T> result;
        // 循环引用防护：嵌套 bean/Map 转换进入时标记源对象，环回到同一对象即抛 ConvertException
        // （自引用/A↔B 不再无限递归导致 StackOverflowError）；正常嵌套与共享引用不受影响
        ConversionContext.enter(source);
        try {
            if (TypeUtils.isMapClass(source.getClass())) {
                result = mapper.mapToBean(CastUtils.toMap((Map<?, ?>) source), config.validator());
            } else {
                result = mapper.beanToBean(source, config.validator());
            }
        } finally {
            ConversionContext.exit(source);
        }
        if (!result.success()) {
            return DefaultResult.errorResult(result.instance(), result.resultMsg());
        } else {
            return DefaultResult.successResult(result.instance());
        }
    }

}
