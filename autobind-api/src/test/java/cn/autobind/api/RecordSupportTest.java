package cn.autobind.api;

import org.junit.Assert;
import org.junit.Assume;
import org.junit.BeforeClass;
import org.junit.Test;

import javax.tools.JavaCompiler;
import javax.tools.ToolProvider;
import java.io.File;
import java.net.URL;
import java.net.URLClassLoader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;

/**
 * record 支持回归测试（第二批特性）。
 *
 * <p>record 的 component accessor 是 name()（非 getName()），目标只有规范构造器（无 setter/无无参构造器）。
 * 实现：RecordUtils（JDK 8 反射访问 record API）+ TypeUtils/BeanClass 识别 + convertToRecord 规范构造器注入
 * + record target 直线路径门控 + null source 全默认参数构造。</p>
 *
 * <p>测试 fixture 用运行时 javax.tools.JavaCompiler 编译 record 字符串（测试源码本身 JDK 8 兼容，
 * 不破坏 CI 的 JDK 8 编译），仅在 JDK 16+ 上编译并执行断言，JDK 8 时 Assume 跳过。</p>
 *
 * @author houqq
 */
public class RecordSupportTest {

    private static boolean jdk16Plus;
    private static Path fixtureDir;
    private static ClassLoader fixtureLoader;

    @BeforeClass
    public static void compileFixtures() throws Exception {
        jdk16Plus = JavaCompiler.class != null && ToolProvider.getSystemJavaCompiler() != null && isJdk16Plus();
        Assume.assumeTrue("record fixtures require JDK 16+", jdk16Plus);
        fixtureDir = Files.createTempDirectory("autobind-record-fixture");
        // record fixture（含普通 bean 源、嵌套 record、零组件 record）
        String source = ""
                + "public class Fixtures {\n"
                + "  public record UserRecord(String name, int age) {}\n"
                + "  public record EmptyRecord() {}\n"
                + "  public record PointRecord(int x, int y) {}\n"
                + "  public record LineRecord(PointRecord start, PointRecord end) {}\n"
                + "  public static class UserBean {\n"
                + "    private String name; private int age;\n"
                + "    public String getName(){return name;} public void setName(String n){this.name=n;}\n"
                + "    public int getAge(){return age;} public void setAge(int a){this.age=a;}\n"
                + "  }\n"
                + "  public static class PointBean {\n"
                + "    private int x; private int y;\n"
                + "    public int getX(){return x;} public void setX(int v){this.x=v;}\n"
                + "    public int getY(){return y;} public void setY(int v){this.y=v;}\n"
                + "  }\n"
                + "}\n";
        compile("Fixtures", source);
        fixtureLoader = new URLClassLoader(new URL[]{fixtureDir.toUri().toURL()}, RecordSupportTest.class.getClassLoader());
        // ByteBuddy 用线程上下文类加载器注入生成的 mapper，需指向 fixtureLoader 才能访问 record fixture 类
        Thread.currentThread().setContextClassLoader(fixtureLoader);
    }

    private static boolean isJdk16Plus() {
        String version = System.getProperty("java.version");
        try {
            if (version.startsWith("1.")) {
                return false;
            }
            int major = Integer.parseInt(version.split("[.-]")[0]);
            return major >= 16;
        } catch (RuntimeException e) {
            return false;
        }
    }

    private static void compile(String className, String source) throws Exception {
        JavaCompiler compiler = ToolProvider.getSystemJavaCompiler();
        Path srcFile = fixtureDir.resolve(className + ".java");
        Files.write(srcFile, source.getBytes("UTF-8"));
        int result = compiler.run(null, null, null, "-d", fixtureDir.toString(), srcFile.toString());
        if (result != 0) {
            throw new IllegalStateException("fixture compile failed: " + className);
        }
    }

    private static Class<?> load(String simpleName) throws Exception {
        return fixtureLoader.loadClass("Fixtures$" + simpleName);
    }

    private static Object newBean(String simpleName, Map<String, Object> values) throws Exception {
        Object bean = load(simpleName).getDeclaredConstructor().newInstance();
        for (Map.Entry<String, Object> entry : values.entrySet()) {
            String setter = "set" + Character.toUpperCase(entry.getKey().charAt(0)) + entry.getKey().substring(1);
            for (java.lang.reflect.Method m : bean.getClass().getMethods()) {
                if (m.getName().equals(setter) && m.getParameterCount() == 1) {
                    m.invoke(bean, entry.getValue());
                    break;
                }
            }
        }
        return bean;
    }

    private static Object readComponent(Object record, String name) throws Exception {
        return record.getClass().getMethod(name).invoke(record);
    }

    // ==================== bean → record ====================

    @Test
    public void testBeanToRecord() throws Exception {
        Map<String, Object> values = new HashMap<>();
        values.put("name", "Jack");
        values.put("age", 30);
        Object bean = newBean("UserBean", values);
        Object record = AutoBind.convert(bean, load("UserRecord"));
        Assert.assertEquals("Jack", readComponent(record, "name"));
        Assert.assertEquals(30, readComponent(record, "age"));
    }

    // ==================== record → bean ====================

    @Test
    public void testRecordToBean() throws Exception {
        Object record = load("UserRecord").getDeclaredConstructor(String.class, int.class).newInstance("Ann", 25);
        Object bean = AutoBind.convert(record, load("UserBean"));
        Assert.assertEquals("Ann", bean.getClass().getMethod("getName").invoke(bean));
        Assert.assertEquals(25, bean.getClass().getMethod("getAge").invoke(bean));
    }

    // ==================== Map → record ====================

    @Test
    public void testMapToRecord() throws Exception {
        Map<String, Object> map = new HashMap<>();
        map.put("name", "Bob");
        map.put("age", 40);
        Object record = AutoBind.mapToBean(map, load("UserRecord"));
        Assert.assertEquals("Bob", readComponent(record, "name"));
        Assert.assertEquals(40, readComponent(record, "age"));
    }

    // ==================== record → record ====================

    @Test
    public void testRecordToRecord() throws Exception {
        Object record = load("UserRecord").getDeclaredConstructor(String.class, int.class).newInstance("Cy", 22);
        Object converted = AutoBind.convert(record, load("UserRecord"));
        Assert.assertEquals("Cy", readComponent(converted, "name"));
        Assert.assertEquals(22, readComponent(converted, "age"));
    }

    // ==================== record → Map ====================

    @Test
    public void testRecordToMap() throws Exception {
        Object record = load("UserRecord").getDeclaredConstructor(String.class, int.class).newInstance("Dan", 33);
        Map<String, Object> map = AutoBind.beanToMap(record);
        Assert.assertEquals("Dan", map.get("name"));
        Assert.assertEquals(33, map.get("age"));
    }

    // ==================== null source → record（全默认参数） ====================

    @Test
    public void testNullSourceToRecord() throws Exception {
        Object record = AutoBind.convert(null, load("UserRecord"));
        Assert.assertNull(readComponent(record, "name"));
        Assert.assertEquals(0, readComponent(record, "age"));
    }

    // ==================== 缺失字段：primitive 默认值 / 引用 null ====================

    @Test
    public void testMissingFieldUsesDefault() throws Exception {
        Map<String, Object> map = new HashMap<>();
        map.put("name", "OnlyName");  // 缺 age（primitive int）
        Object record = AutoBind.mapToBean(map, load("UserRecord"));
        Assert.assertEquals("OnlyName", readComponent(record, "name"));
        Assert.assertEquals(0, readComponent(record, "age"));
    }

    // ==================== 嵌套 record ====================

    @Test
    public void testNestedRecord() throws Exception {
        Object start = load("PointRecord").getDeclaredConstructor(int.class, int.class).newInstance(1, 2);
        Object end = load("PointRecord").getDeclaredConstructor(int.class, int.class).newInstance(3, 4);
        Object line = load("LineRecord").getDeclaredConstructor(start.getClass(), end.getClass()).newInstance(start, end);
        Object converted = AutoBind.convert(line, load("LineRecord"));
        Object cStart = readComponent(converted, "start");
        Object cEnd = readComponent(converted, "end");
        Assert.assertEquals(1, readComponent(cStart, "x"));
        Assert.assertEquals(2, readComponent(cStart, "y"));
        Assert.assertEquals(3, readComponent(cEnd, "x"));
        Assert.assertEquals(4, readComponent(cEnd, "y"));
    }

    // ==================== 零组件 record ====================

    @Test
    public void testEmptyRecord() throws Exception {
        Object record = AutoBind.convert(new HashMap<String, Object>(), load("EmptyRecord"));
        Assert.assertNotNull(record);
        Assert.assertTrue(load("EmptyRecord").isInstance(record));
    }

    // ==================== record target 不走直线路径 ====================

    @Test
    public void testRecordTargetNotDirectMapper() throws Exception {
        Map<String, Object> values = new HashMap<>();
        values.put("name", "X");
        values.put("age", 1);
        Object bean = newBean("UserBean", values);
        Object record = AutoBind.convert(bean, load("UserRecord"));
        // record target 走 convertToRecord（非直线）仍能正确构造
        Assert.assertEquals("X", readComponent(record, "name"));
        Assert.assertEquals(1, readComponent(record, "age"));
    }
}
