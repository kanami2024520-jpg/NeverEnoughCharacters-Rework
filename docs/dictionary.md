# 形码表

## 1. 文件位置

```text
src/main/resources/assets/nech/shape_dict.txt
```

运行时资源路径：

```text
/assets/nech/shape_dict.txt
```

## 2. 生成脚本

```text
scripts/generate_shape_dict.py
```

用法：

```bash
python3 scripts/generate_shape_dict.py /path/to/rime-flypy \
  > src/main/resources/assets/nech/shape_dict.txt
```

输入来自 [rime-flypy](https://github.com/cubercsl/rime-flypy)：

```text
flypydz.dict.yaml
flypy/flypy.primary.dict.yaml
```

脚本只读取单字条目，按 `primary` 的实际编码生成：

```text
字<TAB>双拼<TAB>形码
```

- 有 3 键简码，且全码也在 `primary` 中：简码和全码都写入；
- 有 3 键简码，但全码只在 `flypydz` 中：不写入全码；
- 没有简码：写入全码；
- 每个 `(字, 双拼, 形码)` 一行。

示例：

```text
想	xl	mx
罐	gr	f
东	ds	a
东	ds	ad
金	jb	r
金	jb	ra
合	ge	rk
合	he	r
```

## 3. 字段说明

| 字段 | 说明 |
|---|---|
| 第 1 列 | 单个汉字 |
| 第 2 列 | 双拼码 |
| 第 3 列 | 1 位或 2 位形码 |

- 多音字会有多行；
- 简码和全码是否同时存在，取决于 `primary`；
- `罐` 只有简码，`金`/`东` 简码和全码都有。

## 4. 规模

当前数据：

```text
汉字：8,445
双拼码：414
形码：695
条目：约 12,133
文本大小：约 117 KB
```

放进 jar 后由 zip 压缩。  
当前不额外做 GZIP/二进制压缩。

## 5. 运行时索引

`ShapeMatcher` 启动时构建两个索引：

```text
(双拼, 形码) -> 汉字
汉字 -> [双拼 + 形码候选]
```

支持：

- 精确双拼/形码；
- 反引号单键通配，例如 `j?`、`?a`、`??`；
- 多音字和多个形码；
- 简码/全码是否同时存在，按 `primary` 数据决定；
- 反查：按字取出所有读音和形码候选，供 `/nech code` 使用。

运行时只加载 BMP 内的单字（当前约 8,244 个）。扩展区生僻字不会进入匹配，`/nech code` 会显示“码表无此字”。

## 6. 查询中的形码

```text
jbr; / jbra;   金
grf;           罐
xlmx;          想
dsa; / dsad;   东
```

- 双拼固定 2 键；
- 形码 1~2 键；
- `;` 在字尾，表示结束/缩小范围；
- 省略 `;` 时会尝试 0~2 位形码；
- 反引号表示单个未知键，不是整个字通配。

## 7. 不支持的内容

- 不包含小鹤音形的词级缩写规则；
- 不包含多字词整体编码；
- 匹配是逐字进行的；
- 词级缩写（例如 `dxug` 代表“大学生”）需要额外规则，当前不支持。

## 8. 更新数据

上游 rime-flypy 更新后：

1. 拉取新源码；
2. 重新执行生成脚本；
3. 构建并测试；
4. 更新版本和发布。

形码表变化可能影响匹配结果，建议保留旧版 jar 以便回退。
