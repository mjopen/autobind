package cn.autobind.api;

import cn.autobind.core.exception.ConvertException;
import org.junit.Assert;
import org.junit.Test;

import java.util.HashMap;
import java.util.Map;

/**
 * 循环引用防护回归测试（P0-1，策略：显式报错）。
 *
 * <p>修复前：嵌套 bean/Map 转换无对象级终止条件，自引用或 A↔B 环导致
 * 无限递归 {@link StackOverflowError}；deepSeek 对循环 Map 同样无访问集。</p>
 *
 * <p>修复后：</p>
 * <ul>
 * <li>嵌套 bean/Map 转换（JavaBeanConverter）经 ConversionContext 按对象引用身份跟踪递归路径，
 *     环回到同一对象即抛 {@link ConvertException}（消息含 circular reference）</li>
 * <li>deepSeek 递归嵌套 Map 用 IdentityHashMap 跟踪已访问 Map，遇环停止该分支返回 null</li>
 * <li>共享引用（非环）与正常嵌套不受影响</li>
 * </ul>
 *
 * @author houqq
 */
public class CircularReferenceTest {

    // ==================== 自引用 bean ====================

    @Test
    public void testSelfReferenceBeanThrowsConvertException() {
        Node node = new Node();
        node.setName("self");
        node.setNext(node);  // 自引用环
        try {
            AutoBind.convert(node, NodeDto.class);
            Assert.fail("self-reference should throw ConvertException, not StackOverflowError");
        } catch (ConvertException e) {
            Assert.assertTrue("message should mention circular reference: " + e.getMessage(),
                    e.getMessage() != null && e.getMessage().contains("circular reference"));
        }
    }

    // ==================== A↔B 环 ====================

    @Test
    public void testMutualReferenceCycleThrowsConvertException() {
        A a = new A();
        B b = new B();
        a.setName("a");
        b.setName("b");
        a.setB(b);
        b.setA(a);  // A↔B 环
        try {
            AutoBind.convert(a, ADto.class);
            Assert.fail("A<->B cycle should throw ConvertException, not StackOverflowError");
        } catch (ConvertException e) {
            Assert.assertTrue(e.getMessage() != null && e.getMessage().contains("circular reference"));
        }
    }

    // ==================== 共享引用（非环）不误报 ====================

    @Test
    public void testSharedReferenceNotCycleSucceeds() {
        Node shared = new Node();
        shared.setName("shared");
        Root root = new Root();
        root.setLeft(shared);
        root.setRight(shared);  // 两个字段指向同一对象，但无递归环
        RootDto dto = AutoBind.convert(root, RootDto.class);
        Assert.assertNotNull(dto);
        Assert.assertNotNull(dto.getLeft());
        Assert.assertNotNull(dto.getRight());
        Assert.assertEquals("shared", dto.getLeft().getName());
        Assert.assertEquals("shared", dto.getRight().getName());
    }

    // ==================== 正常嵌套（无环）不受影响 ====================

    @Test
    public void testNormalNestedConversionSucceeds() {
        Node third = new Node();
        third.setName("third");
        Node second = new Node();
        second.setName("second");
        second.setNext(third);
        Node first = new Node();
        first.setName("first");
        first.setNext(second);  // first→second→third 正常链式嵌套，无环
        NodeDto dto = AutoBind.convert(first, NodeDto.class);
        Assert.assertNotNull(dto);
        Assert.assertEquals("first", dto.getName());
        Assert.assertNotNull(dto.getNext());
        Assert.assertEquals("second", dto.getNext().getName());
        Assert.assertNotNull(dto.getNext().getNext());
        Assert.assertEquals("third", dto.getNext().getNext().getName());
    }

    // ==================== deepSeek 循环 Map 防护 ====================

    @Test
    public void testDeepSeekCircularMapDoesNotOverflow() {
        Map<String, Object> map = new HashMap<>();
        map.put("name", "top");
        map.put("self", map);  // Map 自引用环
        // deepSeek 查找存在的 key：正常返回
        MapToBeanTarget hit = AutoBind.mapToBean(map, MapToBeanTarget.class,
                cn.autobind.core.config.ResolveConfigs.defaultConfig().withDeepSeek());
        Assert.assertEquals("top", hit.getName());
        // deepSeek 查找不存在的 key：循环 Map 不再无限递归，正常结束（字段为 null）
        MapToBeanTargetMiss miss = AutoBind.mapToBean(map, MapToBeanTargetMiss.class,
                cn.autobind.core.config.ResolveConfigs.defaultConfig().withDeepSeek());
        Assert.assertNotNull(miss);
        Assert.assertNull(miss.getNotExist());
    }

    // ==================== 测试 POJO ====================

    public static class Node {
        private String name;
        private Node next;

        public String getName() { return name; }
        public void setName(String name) { this.name = name; }
        public Node getNext() { return next; }
        public void setNext(Node next) { this.next = next; }
    }

    public static class NodeDto {
        private String name;
        private NodeDto next;

        public String getName() { return name; }
        public void setName(String name) { this.name = name; }
        public NodeDto getNext() { return next; }
        public void setNext(NodeDto next) { this.next = next; }
    }

    public static class A {
        private String name;
        private B b;

        public String getName() { return name; }
        public void setName(String name) { this.name = name; }
        public B getB() { return b; }
        public void setB(B b) { this.b = b; }
    }

    public static class B {
        private String name;
        private A a;

        public String getName() { return name; }
        public void setName(String name) { this.name = name; }
        public A getA() { return a; }
        public void setA(A a) { this.a = a; }
    }

    public static class ADto {
        private String name;
        private BDto b;

        public String getName() { return name; }
        public void setName(String name) { this.name = name; }
        public BDto getB() { return b; }
        public void setB(BDto b) { this.b = b; }
    }

    public static class BDto {
        private String name;
        private ADto a;

        public String getName() { return name; }
        public void setName(String name) { this.name = name; }
        public ADto getA() { return a; }
        public void setA(ADto a) { this.a = a; }
    }

    public static class Root {
        private Node left;
        private Node right;

        public Node getLeft() { return left; }
        public void setLeft(Node left) { this.left = left; }
        public Node getRight() { return right; }
        public void setRight(Node right) { this.right = right; }
    }

    public static class RootDto {
        private NodeDto left;
        private NodeDto right;

        public NodeDto getLeft() { return left; }
        public void setLeft(NodeDto left) { this.left = left; }
        public NodeDto getRight() { return right; }
        public void setRight(NodeDto right) { this.right = right; }
    }

    public static class MapToBeanTarget {
        private String name;

        public String getName() { return name; }
        public void setName(String name) { this.name = name; }
    }

    public static class MapToBeanTargetMiss {
        private String notExist;

        public String getNotExist() { return notExist; }
        public void setNotExist(String notExist) { this.notExist = notExist; }
    }
}
