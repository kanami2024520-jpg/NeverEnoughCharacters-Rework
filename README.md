# 拼音搜索-Rework
这个是gtnh版本的拼音搜索</br>
通过反编译云佬写的代码,重新编写了这个mod,在nei中添加了更多的选项</br>

## 键盘方案与形码辅助

在 NEI 设置里打开 `拼音搜索-Rework`，可以看到 `键盘方案`，点击循环切换：

```text
全拼
小鹤双拼 + 形码辅助（默认）
小鹤双拼
```

选 `小鹤双拼` 时就是普通小鹤双拼；选 `小鹤双拼 + 形码辅助` 才会解析 `;` 和反引号。
普通双拼例如 `wdke` 可以匹配“外壳”。

NEI 里还有一个 `模糊拼音（仅全拼生效）` 开关：

- 全拼模式：开关打开时，按 `NeverEnoughCharacters.cfg` 里的 `[fuzzy]` 设置生效；关闭时全部模糊音关闭。
- 小鹤双拼 / 小鹤双拼 + 形码：无论开关如何都强制关闭模糊音，避免 `ybff` 误匹配“影粉”。

### 小鹤音形：双拼 + 形码标记

给任意一个单字加 1~2 位形码，用 `;` 分隔（不用按 Shift）：

```text
hljb;ra ingot
```

表示：

```text
hljb   -> 黄金（黄 hl + 金 jb）
;ra    -> 最后一个匹配到的字“金”的形码是 ra
ingot  -> 普通英文搜索词，保持原样
```

也支持多个标记连续写：

```text
xl;mxiids;axi
```

拆开是：

```text
xl;mx   -> 想
ii      -> 吃
ds;a    -> 东
xi      -> 西
```

即“想吃东西”。

也允许前后带普通字面量，例如：

```text
4xjb;raxmlj
```

表示 `4x` + 金（jb;ra）+ 线缆（xm lj）。

反引号 `` ` `` 表示“这一键未知”，不是整字通配。双拼固定 2 键，形码 1~2 键：

```text
j`;ra      -> 声母 j，韵母未知，形码 ra
``;ra      -> 双拼两键都未知，形码 ra
jb;`a      -> 双拼 jb，形码第一键未知，第二键 a
jb;a`      -> 双拼 jb，形码第一键 a，第二键未知
jb;``      -> 双拼 jb，形码 1~2 键都未知
```

注意：

- 带 `;` 的 token 使用**每个字完整的两键双拼 + 可选形码**；
- 不支持小鹤音形的词级缩写（例如 `dxug` 代表“大学生”）；
- 不带 `;` 的 token 完全保持原来的双拼/全拼/英文匹配逻辑；
- `MV`、`HV`、`LV`、`ULV` 等英文/数字 token 会按原样参与匹配。

形码表由 `scripts/generate_shape_dict.py` 从 [rime-flypy](https://github.com/cubercsl/rime-flypy) 生成。

## 内置了基础过滤规则
匹配时分割GT电压 MV能源仓 输入mvnyc 就可以了不需要输入mv nyc</br>
匹配时忽略逗号</br>
匹配时忽略括号</br>
**更符合输入习惯**

支持自定义lua脚本 会在运行的游戏目录下生成pinin的文件夹,你只需要再里面写lua代码就好了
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

**NEI-Guess 1.1以上版本已经内置了NECH 内置的NECH是两个不同的分支 不兼容 不是这个库的问题哈**
