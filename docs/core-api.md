# 核心 API

`core` 包的目标是平台无关：不依赖 Minecraft、Forge 或 NEI。

## 1. `SearchEngine`

```java
package com.asdflj.nech.core;

public interface SearchEngine {
    boolean matches(String text, String query);
}
```

用途：给未来的 JEI/EMI/原版创造搜索适配器一个统一入口。

- `text`：物品名、tooltip 或任何要匹配的文本；
- `query`：玩家输入的搜索串；
- 返回是否匹配。

当前 NEI 适配层提供了一个实现：

```java
public static final SearchEngine SEARCH_ENGINE =
    (text, query) -> contains(text, query);
```

它内部会走 `Match` 的中间件、PinIn、形码猜测和缓存。

## 2. `ShapeMatcher`

```java
package com.asdflj.nech.core;

public final class ShapeMatcher {
    public ShapeMatcher(InputStream shapeData);
    public boolean isAvailable();
    public Boolean match(String name, String query);
    public String toShuangpinQuery(String query);
    public void refresh();
}
```

### `ShapeMatcher(InputStream)`

从输入流读取形码表。资源通常来自：

```text
/assets/nech/shape_dict.txt
```

如果流为 `null`，会记录错误，`isAvailable()` 返回 `false`。

### `Boolean match(String name, String query)`

匹配一个文本和查询。

- 返回 `true`：匹配；
- 返回 `false`：查询有效，但没有匹配；
- 返回 `null`：形码数据不可用或 `query` 为空。

> 当前 NEI 适配层并不会对每个查询都直接调用它。  
> `Match.contains` 先走普通双拼/全拼；普通匹配失败后才调用 `ShapeMatcher`。  
> 这样可以保证 `wdke -> 外壳` 这类正常双拼结果不被形码猜测干扰。

### 查询语法

形码以“字”为单位：双拼固定 2 键，形码 1~2 键。

```text
jbra;         金（jb + ra）
xlmx;         想（xl + mx）
dsad;         东（ds + ad）
```

- 结尾 `;`：明确结束这个字，缩小范围；
- 省略 `;`：解析器会尝试 0~2 位形码；
- token 中可以有普通字面量，例如 `4xjbra;xmlj`；
- 反引号表示“这一键未知”，不是整字通配；
- 双拼/形码模式本身不区分大小写，平台适配层会转小写。

反引号示例：

```text
j`ra;     声母 j，韵母未知，形码 ra
``ra;     双拼两键都未知，形码 ra
jb`a;     双拼 jb，形码第一键未知，第二键 a
jba`;     双拼 jb，形码第一键 a，第二键未知
jb``;     双拼 jb，形码 1~2 键都未知
```

### 匹配规则

- 双拼/形码按连续字符匹配，不做词级缩写；
- 一个 2 键 code pattern 可以包含字母或 `` ` ``；
- 一个 1~2 键 shape pattern 也可以包含字母或 `` ` ``；
- 省略 `;` 时，按“2 位形码 → 1 位形码 → 无形码”的顺序尝试；
- 匹配器内部对 `(tokenPos, namePos)` 做记忆化；
- 外部结果缓存最多 4096 条 `(name, token)`，`refresh()` 时清空。

### `toShuangpinQuery`

当前返回 `null`。  
形码支持可选 `;` 和反引号后，已经没有一个稳定的纯双拼高亮串；保留该方法是为了接口兼容。

### `refresh`

清空内部结果缓存和允许集合缓存。配置重载、模式切换后调用。

## 3. `Match` 适配层

`com.asdflj.nech.utils.Match` 是当前 NEI 平台的搜索适配层，主要公开方法：

| 方法 | 用途 |
|---|---|
| `contains(String text, CharSequence query)` | 主匹配入口 |
| `contains(CharSequence a, CharSequence b)` | 字符串重载 |
| `contains(CharSequence a, CharSequence b, boolean lower)` | 可选转小写 |
| `refresh()` | 刷新 PinIn/形码/缓存配置 |
| `highlightStart` / `highlightRange` | NEI 高亮 |
| `SEARCH_ENGINE` | 通用接口实现 |

### 匹配顺序

```text
1. textMiddleware（Lua 文本规则）
2. containsNormal
   - inputMiddleware（Lua 查询规则）
   - PinIn 全拼/双拼
3. 普通匹配失败后，ShapeMatcher
```

`containsNormal` 是普通匹配；`ShapeMatcher` 只在普通匹配失败后作为 OR 补充。

## 4. 形码数据 API

`ShapeMatcher` 内部构建以下索引：

| 索引 | 内容 |
|---|---|
| `codeToChars` | 双拼码 -> 汉字集合 |
| `charToShapes` | 汉字 -> 1/2 位形码集合 |
| `shapeToChars` | 形码 -> 汉字集合 |

模式中的 `` ` `` 会在这些索引上做通配匹配，例如：

- `j?` 匹配所有以 j 开头的双拼码；
- `?a` 匹配所有以 a 结尾的形码；
- `??` 匹配任意双拼码。

## 5. 示例

```java
try (InputStream in = getClass().getResourceAsStream("/assets/nech/shape_dict.txt")) {
    ShapeMatcher matcher = new ShapeMatcher(in);
    if (matcher.match("黄金 ingot", "hljbra;")) {
        // 匹配
    }
}
```

注意：这个示例只使用形码核心；实际 NEI 搜索还会先走普通双拼/全拼和 Lua 中间件。
