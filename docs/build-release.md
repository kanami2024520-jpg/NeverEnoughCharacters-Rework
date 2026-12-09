# 构建与发布

## 1. 构建环境

- Minecraft 1.7.10 + GTNH Forge 工程；
- Gradle Wrapper；
- 本地/CI 使用 Java 21 可以构建（GTNH 构建插件会处理目标字节码）；
- 需要能访问 GTNH/Maven 依赖。

构建：

```bash
./gradlew build
```

产物目录：

```text
build/libs/
```

## 2. 产物命名

`build.gradle.kts` 中固定：

```kotlin
version = "1.0.0"

base {
    archivesName.set("NEI-1.7.10-GTNH-flypy")
}
```

主 jar：

```text
NEI-1.7.10-GTNH-flypy-1.0.0.jar
```

其他构建产物：

```text
NEI-1.7.10-GTNH-flypy-1.0.0-dev.jar
NEI-1.7.10-GTNH-flypy-1.0.0-dev-preshadow.jar
NEI-1.7.10-GTNH-flypy-1.0.0-sources.jar
```

默认发布只使用主 jar；其他 jar 只保留在 GitHub Actions artifact 里给开发者。

## 3. 发行目录

```text
main
├── 源码、Gradle 构建、GitHub Actions
└── 1.0/NEI-1.7.10-GTNH-flypy-1.0.0.jar
```

发行 jar 直接提交在 `main` 的版本目录，不再维护单独的 `NEI` 分支。

> 二进制放进 Git 会让仓库变大；GitHub Releases/Actions 仍然是主要分发方式，仓库内保留一份便于直接下载。

## 4. GitHub Actions

### 4.1 Build

工作流：

```text
Build NEI-1.7.10-GTNH-flypy
```

触发：

- push 到 `main`；
- PR；
- 手动 `workflow_dispatch`。

使用 GTNH 复用构建流程，执行编译、检查、服务器启动测试，并上传构建 artifacts。

### 4.2 Release

工作流：

```text
Release NEI-1.7.10-GTNH-flypy
```

触发：

- push 到 `main`；
- push `v*` tag；
- 手动 `workflow_dispatch`。

行为：

| 触发 | 发布 |
|---|---|
| `main` push | 更新 `pre-latest` 预发布（prerelease=true） |
| `v*` tag | 发布对应 tag 的正式版本（prerelease=false） |

正式发布只上传：

```text
NEI-1.7.10-GTNH-flypy-1.0.0.jar
```

不会把 dev/sources/preshadow 放进 Release asset。

## 5. 发布正式版

确认代码和 Action 构建通过后：

```bash
git tag v1.0.0
git push origin v1.0.0
```

然后 Release 工作流会用 `v1.0.0` 创建正式 Release，并设为 latest。

如果只是日常构建，不需要打 tag；`main` push 会自动更新 `pre-latest`。

## 6. 更新 main 的发行目录

当前 `main` 结构：

```text
1.0/NEI-1.7.10-GTNH-flypy-1.0.0.jar
```

发布新版本时：

1. 下载 Action/Release 的主 jar；
2. 在 `main` 新建版本目录，例如 `1.1/`；
3. 放入 `NEI-1.7.10-GTNH-flypy-<version>.jar`；
4. 提交并推送 `main`；
5. 打 `v<version>` tag 触发正式 Release。

## 7. 版本号

当前版本：

```text
1.0.0
```

版本号在 `build.gradle.kts` 的 `version` 中维护。  
发布新版本时同步修改版本号、tag 和 `main` 的版本目录。
