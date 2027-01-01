package cn.autobind.api;

import cn.autobind.core.config.ResolveConfigs;
import org.junit.Assert;
import org.junit.Test;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

/**
 * 并发正确性回归测试：共享状态下的交叉发布与实例隔离。
 *
 * <p>P0-2：AbstractBeanMapper 源类→mapper 单槽缓存。修复前 sourceToMapMapper 与
 * sourceToMapMapperClass 为两个独立 volatile 字段，先写 mapper 再写 class，
 * 并发处理不同运行时源类时另一线程可能读到"旧 class + 新 mapper"组合，
 * 对错误源类调用生成的 getter（ClassCastException/NoSuchMethodError）或错误转换。
 * 修复后为单个 volatile 不可变绑定对象 {sourceClass, mapper} 一次原子发布。</p>
 *
 * <p>通过开启 deepSeek 强制走非直线 getAndConvertSourceMap 路径触发该缓存，
 * 多线程交替转换不同源类型，验证结果正确且无异常。</p>
 *
 * @author houqq
 */
public class ConcurrencyCorrectnessTest {

    private static final int THREADS = 8;
    private static final int ITERATIONS = 500;

    @Test
    public void testConcurrentMultiSourceTypeConversion() throws InterruptedException {
        ExecutorService pool = Executors.newFixedThreadPool(THREADS);
        CountDownLatch ready = new CountDownLatch(THREADS);
        CountDownLatch start = new CountDownLatch(1);
        CountDownLatch done = new CountDownLatch(THREADS);
        List<Throwable> errors = Collections.synchronizedList(new ArrayList<>());
        List<String> mismatches = Collections.synchronizedList(new ArrayList<>());

        for (int t = 0; t < THREADS; t++) {
            final boolean useA = (t % 2 == 0);
            pool.submit(() -> {
                ready.countDown();
                try {
                    start.await();
                    for (int i = 0; i < ITERATIONS; i++) {
                        if (useA) {
                            SourceA source = new SourceA();
                            source.setName("a" + i);
                            source.setAge(i);
                            Target target = AutoBind.convert(source, Target.class,
                                    ResolveConfigs.defaultConfig().withDeepSeek());
                            if (!("a" + i).equals(target.getName()) || target.getAge() == null || target.getAge() != i) {
                                mismatches.add("A: expected name=a" + i + " age=" + i
                                        + " but got name=" + target.getName() + " age=" + target.getAge());
                            }
                        } else {
                            SourceB source = new SourceB();
                            source.setName("b" + i);
                            source.setAge(String.valueOf(i));
                            Target target = AutoBind.convert(source, Target.class,
                                    ResolveConfigs.defaultConfig().withDeepSeek());
                            if (!("b" + i).equals(target.getName()) || target.getAge() == null || target.getAge() != i) {
                                mismatches.add("B: expected name=b" + i + " age=" + i
                                        + " but got name=" + target.getName() + " age=" + target.getAge());
                            }
                        }
                    }
                } catch (Throwable e) {
                    errors.add(e);
                } finally {
                    done.countDown();
                }
            });
        }

        ready.await();
        start.countDown();
        boolean finished = done.await(60, TimeUnit.SECONDS);
        pool.shutdownNow();

        Assert.assertTrue("conversion did not finish in time", finished);
        if (!errors.isEmpty()) {
            Assert.fail("concurrent conversion threw " + errors.size() + " errors, first: " + errors.get(0));
        }
        if (!mismatches.isEmpty()) {
            Assert.fail("concurrent conversion produced " + mismatches.size() + " mismatches, first: " + mismatches.get(0));
        }
    }

    // ==================== 测试 POJO ====================

    public static class SourceA {
        private String name;
        private int age;

        public String getName() { return name; }
        public void setName(String name) { this.name = name; }
        public int getAge() { return age; }
        public void setAge(int age) { this.age = age; }
    }

    public static class SourceB {
        private String name;
        private String age;

        public String getName() { return name; }
        public void setName(String name) { this.name = name; }
        public String getAge() { return age; }
        public void setAge(String age) { this.age = age; }
    }

    public static class Target {
        private String name;
        private Integer age;

        public String getName() { return name; }
        public void setName(String name) { this.name = name; }
        public Integer getAge() { return age; }
        public void setAge(Integer age) { this.age = age; }
    }
}
