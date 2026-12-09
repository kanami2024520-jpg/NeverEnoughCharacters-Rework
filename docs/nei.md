# NEI 适配层

NEI 相关代码在：

```text
com.asdflj.nech.platform.nei
```

目前有两个搜索 Provider 和一个注册入口。

## 1. `NEIConfig`

```java
public class NEIConfig implements IConfigureNEI {
    public void loadConfig() {
        API.addSearchProvider(new NechSearchParserProvider());
        API.addSearchProvider(new NechTooltipSearchParserProvider());
    }
}
```

只注册搜索 Provider，不再注册任何 NEI 设置按钮/选项页。

所有配置都在：

```text
config/NeverEnoughCharacters.cfg
```

## 2. 默认物品名搜索

`NechSearchParserProvider`：

- 前缀：`\0`（无前缀，默认搜索）；
- 搜索模式：`ALWAYS`；
- 匹配语言：`zh_*`；
- 匹配对象：`item.getDisplayName()`，转小写；
- 查询：`searchText` 转小写后交给 `Match.contains`。

流程：

```text
物品显示名 -> lower
搜索词 -> lower
Match.contains(displayName, searchText)
```

`Match` 内部：

```text
Lua text middleware
  -> 普通双拼/全拼（PinIn）
  -> 形码猜测（普通匹配失败时）
```

## 3. Tooltip 搜索

`NechTooltipSearchParserProvider`：

- 前缀：`#`；
- 匹配对象：物品 tooltip 文本（去掉第一行显示名）；
- tooltip 文本和查询都转小写；
- tooltip 结果用 `ConcurrentHashMap` 按 ItemStack 缓存；
- 仍然调用 `Match.contains`。

所以：

```text
#ingot
```

会搜 tooltip，而不是物品名。

## 4. `$`、`@`、`&` 这些前缀

- `@`：按模组过滤，NEI/GTNH NEI 自带；
- `$`：按矿物词典过滤，NEI/GTNH NEI 自带；
- `&`：按物品 ID 匹配，NEI/GTNH NEI 自带；
- `#`：tooltip 搜索，由本 mod 的 `NechTooltipSearchParserProvider` 提供。

本 mod 不处理 `@/$/&`，它们由 NEI 自己的 Provider 处理。

## 5. 匹配入口 `Match`

`com.asdflj.nech.utils.Match` 是 NEI 适配层的核心工具类：

- 应用 Lua `textMiddleware`；
- 应用 `inputMiddleware`（Lua 查询规则、电压拆分）；
- 调用 `CoreMatchEngine.normalContains`；
- 普通匹配失败后调用 `CoreMatchEngine.shapeMatch`；
- 结果缓存与高亮。

### 匹配顺序

```text
1. textMiddleware
2. containsNormal
   - inputMiddleware
   - CoreMatchEngine.normalContains
3. 如果普通匹配失败：
   CoreMatchEngine.shapeMatch
```

普通双拼/全拼优先，避免形码猜测影响 `wdke -> 外壳` 这类正常查询。

### 高亮

- 普通双拼/全拼：`highlightRange` 用 PinIn 字符匹配；
- 形码查询：目前不做精确高亮（`ShapeMatcher.toShuangpinQuery` 返回 `null`）。

## 6. 缓存

- `Match` 内部 `inputCache`：缓存上一轮中间件处理后的查询；
- `ShapeMatcher`：
  - `(tokenPos, namePos)` 记忆化；
  - `(itemName, token)` 结果缓存，最多 4096 条；
  - `refresh()` 时清空。

## 7. ASM / Mixin

`com.asdflj.nech.core.transform` 和 `core.mixins` 保存针对其他模组搜索框的 ASM/Mixin 兼容：

- AE2 终端；
- GT 终端/搜索；
- BQ、Logistics Pipes、Controlling 等。

这些是 **NEI/GTNH 平台专属**，不属于 `core` 搜索算法；移植到 JEI/EMI 时不一定要搬。

## 8. 已知限制

- 仅面向 1.7.10 + GTNH NEI 2.0；
- 原版 NEI 1.x 理论可用，但未保证；
- NEI 设置界面不再显示 NECH 选项；
- 搜索语言依赖 `zh_*`；
- NEI 之外的搜索栏（AE2/RS/GT 等）通过 ASM 兼容，默认不保证所有版本。
