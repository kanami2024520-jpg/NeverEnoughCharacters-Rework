# 移植指南（JEI / EMI / 原版创造搜索）

当前仓库只实现了 NEI 1.7.10 适配。`core` 已经提供了平台无关的基础，但还没有完整的 `CoreMatchEngine`。

## 1. 可复用的部分

```text
com.asdflj.nech.core.SearchEngine
com.asdflj.nech.core.ShapeMatcher
assets/nech/shape_dict.txt
scripts/generate_shape_dict.py
```

- `ShapeMatcher`：双拼、形码、反引号、缓存；
- `SearchEngine`：`boolean matches(String text, String query)` 通用接口；
- 形码表：与 Minecraft 版本无关。

## 2. 暂不可直接复用的部分

```text
com.asdflj.nech.utils.Match
com.asdflj.nech.utils.PinInPlugin
com.asdflj.nech.utils.LuaPlugin
com.asdflj.nech.platform.nei
com.asdflj.nech.core.transform
com.asdflj.nech.core.mixins
```

原因：

- `Match` 依赖 PinIn 和 NEI 搜索流的假设；
- `PinInPlugin`/`LuaPlugin` 依赖 Forge 客户端命令和游戏目录；
- `platform.nei` 使用 NEI API；
- ASM/Mixin 目标是具体模组 GUI。

## 3. 推荐的新平台结构

```text
core/
    平台无关形码与接口
common/
    Match 逻辑、Lua 中间件、配置对象（目标）
platform/nei/
platform/jei-1.12.2/
platform/jei-1.20.1/
platform/emi-1.20.1/
platform/vanilla-1.20.1/
```

最好是 **多 Gradle 模块**，而不是用 Git 分支 merge 平台代码。

## 4. 实现新平台适配器

### 第一步：提供搜索文本

从目标搜索 API 获取：

- 物品显示名；
- tooltip（如果支持）；
- 当前查询串。

### 第二步：实现 `SearchEngine`

```java
public final class MyPlatformSearchEngine implements SearchEngine {
    @Override
    public boolean matches(String text, String query) {
        // 1. 普通拼音/双拼
        // 2. 失败后 ShapeMatcher
        // 3. 返回结果
    }
}
```

当前 NEI 的参考实现是 `Match.SEARCH_ENGINE`。

### 第三步：接入平台搜索过滤

- JEI：接入 JEI 的搜索过滤/搜索 Provider；
- EMI：接入 EMI 搜索索引/过滤；
- 原版创造搜索：Mixin 到创造模式搜索过滤；
- 其他搜索栏：单独适配，不要放进 core。

### 第四步：配置

- 新平台用自己的配置文件格式；
- 保持三个模式：`quanpin`、`xiaohe`、`xiaohe_shape`；
- 读取后映射到核心匹配配置；
- 提供热重载命令/按钮。

### 第五步：Lua（可选）

当前 Lua 依赖 Forge/游戏目录/NEI 环境。新平台可以：

- 移植 LuaJ 加载器和中间件；
- 或暂时只提供 Java 配置，不启用 Lua。

## 5. 平台差异与难点

| 平台 | 主要工作 | 难度 |
|---|---|---|
| NEI 1.7.10 | 当前已实现 | — |
| JEI 1.12.2 | 搜索 Provider、物品名、配置 | 中 |
| JEI 1.20.1 | 新 API/映射、配置 | 中 |
| EMI 1.20.1 | EMI 搜索索引/过滤 | 中高 |
| 原版创造搜索 | Mixin 到搜索过滤 | 中 |
| AE2/RS/GT 终端 | 每个 GUI 单独适配/ASM | 高，按需 |

## 6. 移植时不要做的事

- 不要把 NEI 的 `ISearchParserProvider` 带进 core；
- 不要把 `Match` 的 Forge/NEI 假设直接复制到新平台；
- 不要在 core 里引用 `net.minecraft`、JEI、EMI、NEI 类型；
- 不要依赖 Git 分支 merge 来复用 core，容易冲突。

## 7. 当前状态

- `ShapeMatcher`、`CoreMatchEngine` 已平台无关；
- `SearchEngine` 接口已存在；
- `CoreMatchEngine` 已包含 PinIn、键盘、模糊音和形码；
- `Match` 只保留 Lua 中间件、缓存、高亮和 NEI 适配。
