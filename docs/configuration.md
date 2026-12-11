# 配置与命令

配置统一在：

```text
config/NeverEnoughCharacters.cfg
```

本项目**不再使用 NEI 设置界面**，也没有每个 Lua 脚本的单独开关。

## 1. 三种键盘模式

```text
[general]
S:KeyboardType=quanpin
```

| 值 | 含义 |
|---|---|
| `quanpin` | 全拼 |
| `xiaohe` | 小鹤双拼 |
| `xiaohe_shape` | 小鹤双拼 + 形码辅助 |

不再需要 `EnableShapeMarker`。  
`xiaohe_shape` 会启用 `;` 形码、反引号单键通配和自动猜测。

形码表按 `primary` 的实际编码决定简码/全码：

- 有 3 键简码，且全码也在 `primary` 中：简码和全码都匹配；
  - 例如 `罐` 只有简码 `grf`，`grff` 不匹配；
  - `金` 同时有 `jbr` 和 `jbra`，两者都匹配；
  - `东` 同时有 `dsa` 和 `dsad`，两者都匹配；
- 没有简码的字使用全码，例如 `想` 用 `xlmx`。

## 2. 模糊音

```text
[fuzzy]
B:EnableFuzzy=true
```

- `EnableFuzzy` 是总开关，**只对全拼生效**；
- 全拼下总开关打开时，再按单项生效：

```text
[ fuzzy ]
EnableFZh2Z
EnableFSh2S
EnableFCh2C
EnableFAng2An
EnableFIng2In
EnableFEng2En
EnableFU2V
```

- `xiaohe` / `xiaohe_shape` 无论总开关如何都强制关闭模糊音。

## 3. Lua 规则

```text
[lua]
B:EnableLuaRules=true
```

- 开启时加载内置 `common.lua`、`gtnh.lua` 以及 `pinin/` 下所有用户脚本；
- 关闭时逗号、括号、GT 电压和用户 Lua 全部不生效；
- 没有单脚本开关。

脚本位置：

```text
pinin/common.lua
pinin/gtnh.lua
pinin/*.lua
```

详细 Lua API 见 [lua.md](lua.md)。

## 4. 命令

所有功能统一在 `/nech`：

```text
/nech reload
```

重新读取 cfg、重建 Lua 中间件、刷新 PinIn/形码配置。

```text
/nech mode quanpin
/nech mode xiaohe
/nech mode xiaohe_shape
```

切换模式，并写回 `KeyboardType`。

```text
/nech fuzzy true|false
/nech lua true|false
```

布尔值支持：

```text
true / false / on / off / 1 / 0 / 开 / 关
```

这些设置命令都会**保存到 cfg**，不只是改内存。

调试命令：

```text
/nech verbose true|false
/nech profile
```

`verbose` 只改运行时，不写 cfg。

### 查询编码

```text
/nech code 金锭
```

输出：

```text
[金锭]  2 字
  金: jb + r/ra → jbr | jbra
  锭: dk + jr → dkjr
  双拼: jbdk
  最短: jbrdkjr
  最长: jbradkjr
```

- 每行格式：`字: 双拼 + 形码 → 组合码`；
- 一个词里有多个字时逐字分行；
- 多音字每个读音一行；
- 连续的非中文（如 `4x`）合并成一行，标“原样”；
- 码表没有的字标“码表无此字”，汇总码里用 `?`；
- `最短` 取双拼 + 最短形码，`最长` 取双拼 + 最长形码，都取首读音；
- 一次最多查询 8 个词，每个词最多 24 个字符；
- 当前模式不是 `xiaohe_shape` 时，末尾会提示形码未启用。

## 5. 修改后如何生效

方式一：

```text
/nech reload
```

方式二：重启游戏。

## 6. 推荐流程

1. 用 `/nech mode xiaohe_shape` 切到小鹤 + 形码；
2. 用 `/nech fuzzy true` 或 `false` 控制全拼模糊音；
3. 用 `/nech lua true` 或 `false` 统一开关 Lua 规则；
4. 改了 Lua 文件后执行 `/nech reload`。

## 7. 配置写入实现

`NechConfig` 使用 Forge `Configuration` 读写 cfg：

```java
NechConfig.setMode("xiaohe_shape");
NechConfig.setFuzzy(false);
NechConfig.setLuaRules(true);
NechConfig.reload();
```

`setMode` 等方法会写入文件再重新加载，避免内存与 cfg 不一致。
