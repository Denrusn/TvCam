# AGENTS.md

## 项目约定

### 构建与测试

- 本项目的构建和测试**统一在 GitHub Actions 中完成**，工作流位于 `.github/workflows/build-apk.yml`（单元测试 + Debug APK 打包，打 `v*` 标签时发布 Release）。
- **禁止在本地安装任何用于 APK 构建的环境和依赖**，包括但不限于 JDK、Android SDK、Gradle 及相关构建工具链；也不要在本地执行 `./gradlew` 的 build / assemble / test 等会拉取构建依赖的命令。
- 本地只进行源码阅读、编辑和静态检查。
- 每次代码修改完成后，**自动提交并推送到 GitHub 触发 GitHub Actions 构建，持续跟踪构建状态，如发现构建失败或测试报错则及时定位并修复，直到流水线通过**。
