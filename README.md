# 拼音搜索-Rework-flypy

> **本项目使用 AI 辅助编写。**

这是基于 NeverEnoughCharacters-Rework 的小鹤双拼/音形搜索分支，在 NEI 中支持小鹤双拼、小鹤双拼 + 形码辅助、全拼，以及反引号单键通配。键盘模式和模糊音统一在 `config/NeverEnoughCharacters.cfg` 中配置。

GitHub: https://github.com/kanami2024520-jpg/NeverEnoughCharacters-Rework-flypy

## 配置（cfg）

键盘模式和模糊音不再通过 NEI 界面维护，统一改：

```text
config/NeverEnoughCharacters.cfg
```

### 三种模式

```text
[general]
S:KeyboardType=quanpin
B:EnableShapeMarker=false
```

```text
全拼                 KeyboardType=quanpin
小鹤双拼             KeyboardType=xiaohe  + EnableShapeMarker=false
小鹤双拼 + 形码辅助  KeyboardType=xiaohe  + EnableShapeMarker=true
```

`EnableShapeMarker` 只在 `KeyboardType=xiaohe` 时有效。

### 模糊音

```text
[fuzzy]
B:EnableFuzzy=true
```

- `EnableFuzzy` 是总开关，仅在全拼模式生效。
- 全拼模式下，总开关打开时，再按 `EnableFZh2Z`、`EnableFIng2In` 等各项设置生效。
- 小鹤双拼 / 小鹤双拼 + 形码：无论总开关如何都强制关闭模糊音，避免 `ybff` 误匹配“影粉”。

### Lua 规则

```text
[lua]
B:EnableLuaRules=true
```

内置过滤规则现在也走 Lua：

- `common.lua`：匹配时忽略逗号和括号；
- `gtnh.lua`：匹配时分割 GT 电压，例如 `mvnyc` -> `mv` + `nyc`。

这两个脚本会在首次启动时释放到 `pinin/` 目录，用户自己放的 `.lua` 也会一起加载。  
没有单独的脚本开关，只有 `EnableLuaRules` 总开关。NEI 设置界面不再提供 NECH 选项。

改完 cfg 后可以在游戏里执行：

```text
/necf reload
```

热重载配置和 Lua 脚本，不需要重启游戏。

也可以在游戏里改开关：

```text
/necf mode quanpin
/necf mode xiaohe
/necf mode xiaohe_shape

/necf keyboard quanpin|xiaohe
/necf shape true|false
/necf fuzzy true|false
/necf lua true|false
```

这些命令会同步写回 `NeverEnoughCharacters.cfg`。

## Core

核心匹配已经剥离到平台无关的 `com.asdflj.nech.core`：

- `SearchEngine`：`boolean matches(String text, String query)` 接口；
- `ShapeMatcher`：双拼 + 形码 + 反引号通配，不依赖 Minecraft/NEI；
- `Match.SEARCH_ENGINE`：当前 NEI 适配层对接口的实现。

以后接 JEI/EMI/原版创造搜索时，只需要写平台适配层，核心匹配可以直接复用。

### 小鹤音形：双拼 + 形码标记

推荐把 `;` 放在字的结尾：

```text
jbra;     金
xlmx;     想
dsad;     东
```

例如：

```text
hljbra; ingot
```

表示：

```text
hljbra;  -> 黄金（黄 hl + 金 jb + 形码 ra，; 结尾）
ingot    -> 普通英文搜索词，保持原样
```

也可以连续写：

```text
xlmx;iidsad;xi
```

拆开是：

```text
xlmx;   -> 想
ii      -> 吃
dsad;   -> 东
xi      -> 西
```

即“想吃东西”。

### 省略 `;` 自动猜

匹配顺序：

1. 先按普通双拼/全拼匹配；
2. 普通匹配没有结果时，再尝试形码猜测；
3. token 里带 `;` 或反引号时，优先按形码规则解析。

进入形码解析后，后面的字可以省略 `;`，程序会尝试 0~2 位形码的所有可能：

```text
jbraxlmx;    -> 金 + 想（jbra 省略了 ;）
jbra;xlmxii  -> 金 + 想 + 吃（xlmx 省略了 ;）
jbra         -> 普通双拼没结果时，会尝试金（jb + 形码 ra）等形码解释
```

加 `;` 是为了明确结束这个字、缩小范围；不加就让程序猜。

也允许前后带普通字面量，例如：

```text
4xjbra;xmlj
```

表示 `4x` + 金（jbra;）+ 线缆（xm lj）。

反引号 `` ` `` 表示“这一键未知”，不是整字通配。双拼固定 2 键，形码 1~2 键：

```text
j`ra;      -> 声母 j，韵母未知，形码 ra
``ra;      -> 双拼两键都未知，形码 ra
jb`a;      -> 双拼 jb，形码第一键未知，第二键 a
jba`;      -> 双拼 jb，形码第一键 a，第二键未知
jb``;      -> 双拼 jb，形码 1~2 键都未知
```

注意：

- 带 `;` / 反引号时优先按形码解析；不带时先走普通双拼，普通双拼失败后再尝试形码猜测；
- 省略 `;` 时会尝试所有可能，结果会变多，也可能出现误匹配；
- 不支持小鹤音形的词级缩写（例如 `dxug` 代表“大学生”）；
- 不带 `;` / 反引号的 token 先走原来的双拼/全拼/英文逻辑；没有结果时再尝试形码猜测；
- `MV`、`HV`、`LV`、`ULV` 等英文/数字 token 会按原样参与匹配。

`ShapeMatcher` 内部带 `(itemName, token)` 结果缓存，重复搜索/退格不会重复计算。

形码表由 `scripts/generate_shape_dict.py` 从 [rime-flypy](https://github.com/cubercsl/rime-flypy) 生成。

## 内置了基础过滤规则
匹配时分割GT电压 MV能源仓 输入mvnyc 就可以了不需要输入mv nyc</br>
匹配时忽略逗号</br>
匹配时忽略括号</br>
**更符合输入习惯**

支持自定义 Lua 脚本。运行目录下会生成 `pinin/` 文件夹，把 `.lua` 放进去即可；`EnableLuaRules=true` 时会全部加载。
下面是示例
```lua
function text_handler(s)
-- 如果你不做任何操作则返回原来的文本 不能为空
  return s
end

function input_handler(s)
-- 返回字符串表,java会将表内所有的str对文本进行and运算,所有的结果为true则匹配成功,如果你不想做任何操作则返回nil或者空的数组
  return nil
end

function name()
-- 返回脚本名字,方便在nei里面单独启用或者关闭
  return ""
end
```


