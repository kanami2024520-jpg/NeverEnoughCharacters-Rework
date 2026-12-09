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
jbr; / jbra;   金（简码、全码都保留）
grf;           罐（只有简码，grff 不匹配）
dsa; / dsad;   东（简码、全码都保留）
xlmx;          想（无简码，使用全码）
```

- 结尾 `;`：明确结束这个字，缩小范围；
- 省略 `;`：解析器会尝试 0~2 位形码；
- token 中可以有普通字面量，例如 `4xjbr;xmlj`；
- 反引号表示“这一键未知”，不是整字通配；
- 双拼/形码模式本身不区分大小写，平台适配层会转小写。

反引号示例：

```text
j`r;      声母 j，韵母未知，形码 r
``r;      双拼两键都未知，形码 r
jb`;      双拼 jb，形码第一键未知
jbr;      双拼 jb，形码 r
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
| `entries` | `(字, 双拼, 形码)` 条目集合 |

数据按 `primary` 的实际编码生成：

- 有 3 键简码，且全码也在 `primary` 中：简码和全码都保留；
- 有 3 键简码，但全码只在 `flypydz` 中：不保留全码；
- 没有简码：使用全码。

例如：

- `金`：`jbr` 和 `jbra` 都匹配；
- `罐`：只有 `grf` 匹配，`grff` 不匹配；
- `东`：`dsa` 和 `dsad` 都匹配；
- `想`：使用 `xlmx`。

模式中的 `` ` `` 会在条目上做通配匹配，例如：

- `j?` 匹配所有以 j 开头的双拼码；
- `?a` 匹配所有以 a 结尾的形码；
- `??` 匹配任意双拼码。

## 5. `CoreMatchEngine` 目标设计（下一阶段）

当前 `core` 只有 `ShapeMatcher`；PinIn、键盘和模糊音仍在 `utils.Match`。  
下一步把普通拼音和形码统一进 core：

```text
core/
├── SearchEngine.java       接口
├── SearchOptions.java      键盘 / 模糊音 / 形码开关
├── PinInLoader.java        PinIn 字典加载 + 扩展字符
├── ShapeMatcher.java       形码匹配
└── CoreMatchEngine.java    PinIn + 形码
```

### `SearchOptions`

```java
public final class SearchOptions {
    public final Keyboard keyboard;   // PinIn Keyboard
    public final boolean fZh2Z;
    public final boolean fSh2S;
    public final boolean fCh2C;
    public final boolean fAng2An;
    public final boolean fIng2In;
    public final boolean fEng2En;
    public final boolean fU2V;
    public final boolean shapeMarker;
}
```

### `CoreMatchEngine`

```java
public final class CoreMatchEngine implements SearchEngine {
    public CoreMatchEngine(InputStream shapeData);
    public void configure(SearchOptions options);
    public boolean normalContains(String text, String query);
    public Boolean shapeMatch(String text, String query);
    public boolean matches(String text, String query);
    public PinIn pinIn();
    public void refresh();
}
```

职责：

- `normalContains`：纯 PinIn 全拼/双拼；
- `shapeMatch`：`ShapeMatcher`，仅在 `shapeMarker=true` 且普通匹配失败后使用；
- `matches`：`normalContains || shapeMatch`；
- `pinIn()`：给 NEI 高亮和旧接口复用；
- `configure`：把 cfg 的键盘/模糊音/形码开关应用到 PinIn；
- `refresh`：清空形码缓存。

### `Match` 的职责变化

`Match` 保留平台相关部分：

- Lua `textMiddleware` / `inputMiddleware`；
- NEI 输入缓存；
- 高亮；
- `SEARCH_ENGINE` 适配。

普通匹配和形码匹配改为调用 `CoreMatchEngine`。  
这样 JEI/EMI/原版适配器只需要：

1. 构造 `CoreMatchEngine`；
2. 从平台配置生成 `SearchOptions`；
3. 提供物品名/tooltip 和查询。

### 迁移步骤

1. 新增 `SearchOptions` / `PinInLoader` / `CoreMatchEngine`；
2. 把 `Match.Loader`、PinIn `context`、形码 `ShapeMatcher` 移入 core；
3. `Match` 改为委托；
4. `NechConfig` 增加 `toSearchOptions()`；
5. 保持 NEI 行为不变，跑现有测试；
6. 之后再接 JEI/EMI 时复用 `CoreMatchEngine`。

当前这一步尚未实现，属于下一阶段的独立 PR。

## 6. 示例

```java
try (InputStream in = getClass().getResourceAsStream("/assets/nech/shape_dict.txt")) {
    ShapeMatcher matcher = new ShapeMatcher(in);
    if (matcher.match("黄金 ingot", "hljbr;")) {
        // 匹配
    }
}
```

注意：这个示例只使用形码核心；实际 NEI 搜索还会先走普通双拼/全拼和 Lua 中间件。
