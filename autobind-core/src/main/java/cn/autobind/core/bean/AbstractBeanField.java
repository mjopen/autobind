package cn.autobind.core.bean;

import cn.autobind.core.exception.AutoBindException;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.Objects;

/**
 * @author houqq
 * @version 1.0.0
 * @description
 * @date 2026/03/27
 */
public abstract class AbstractBeanField implements BeanField {

    private final BeanClass beanClass;

    private final Field field;

    private final Method writeMethod;

    private final Method readMethod;

    private final boolean beanType;

    public AbstractBeanField(Field field, BeanClass beanClass, boolean beanType)  {
        if (field == null || Modifier.isStatic(field.getModifiers()) || beanClass == null) {
            throw new IllegalArgumentException("field or impl class can not be null");
        }
        this.field = field;
        this.field.setAccessible(true);
        this.beanClass = beanClass;
        this.writeMethod = BeanClass.findWriteMethod(field);
        this.readMethod = BeanClass.findReadMethod(field);
        // record 字段只要求读访问器（component accessor），writeMethod 为 null（不可变，构造器注入）；
        // 普通 bean 字段要求读、写方法同时存在
        boolean recordField = cn.autobind.core.utils.RecordUtils.isRecord(field.getDeclaringClass());
        if (this.readMethod == null || (!recordField && this.writeMethod == null)) {
            throw new IllegalStateException("read or write method not found");
        }
        this.beanType = beanType;
    }


    @Override
    public Field getField() {
        return field;
    }

    @Override
    public Method getWriteMethod() {
        return writeMethod;
    }

    @Override
    public Method getReadMethod() {
        return readMethod;
    }

    @Override
    public void setValue(Object bean, Object value) {
        if (field == null) {
            throw new AutoBindException("bean bind exception: field not found");
        } else {
            try {
                if (bean == null) {
                    throw new AutoBindException("bean bind exception: target not found");
                }
                field.set(bean, value);
            } catch (Throwable e) {
                throw new AutoBindException("bean bind exception: field set error");
            }
        }
    }

    @Override
    public Class<?> getType() {
        if (field == null) {
            throw new AutoBindException("bean bind exception: field not found");
        }
        return field.getType();
    }


    @Override
    public BeanClass getBeanClass() {
        return beanClass;
    }

    @Override
    public boolean equals(Object o) {
        if (o == null || getClass() != o.getClass()) return false;
        AbstractBeanField that = (AbstractBeanField) o;
        return Objects.equals(beanClass, that.beanClass) && Objects.equals(field, that.field);
    }

    @Override
    public int hashCode() {
        return Objects.hash(beanClass, field);
    }

    @Override
    public Object getValue(Object bean) {
        if (bean == null) {
            return null;
        }
        try {
            return field.get(bean);
        } catch (Throwable e) {
            throw new IllegalStateException("bean bind exception", e);
        }
    }

    @Override
    public boolean beanType() {
        return beanType;
    }
}
