# FastTV 标准版发布

在仓库根目录的 main 分支执行。准备 Python 3.10 以上、Git、项目所需的 JDK 和 Android SDK，设置 ANDROID_HOME。签名在本机完成，GitHub 只接收已签名的标准版 APK。签名证书必须与已安装的 FastTV 一致。

## 发布新版本

1. 审查并暂存这次要发的源码。把中英文说明写在 `local/notes.md`，每条一行，格式见下文。
2. 把命令里的版本换成目标版本。脚本从上次提交读取版本，更新 versionName 并递增 versionCode，运行标准版单元测试和 Release 构建。若源码已提前改好版本号，会检查它与目标版本一致并且版本码递增。
3. 先省略 `--push` 可只在本地准备。电视验证通过后，使用 `--apk` 指向实测文件，保留完全相同的安装包。此参数跳过构建和 Android 单元测试，只应用于已经验证过的当前源码产物。

```sh
python tools/release_fasttv.py prepare 1.0.15 --notes local/notes.md
git diff --stat
python tools/release_fasttv.py prepare 1.0.15 --notes local/notes.md --apk app/build/outputs/apk/standard/release/app-standard-release.apk --push
```

直接构建并发布时只需一条命令。

```sh
python tools/release_fasttv.py prepare 1.0.15 --notes local/notes.md --push
```

更新说明示例

```md
## 中文
- 调整控制中心的焦点反馈。

## English
- Refine focus feedback in Control Center.
```

## 自动检查与重试

- 脚本校验标准版包名、版本和签名，写入 `download/version.txt`、`download/notes.json` 和 `download/aerial-standard.apk`，保留历史记录。`--push` 提交已暂存的改动及这些版本文件，将 main 与轻量标签一起推送。普通开发提交不会发布。
- [Publish FastTV](https://github.com/zxv-199/aerial-fork/actions/workflows/fasttv-release.yml) 在推送 `vX.Y.Z` 标签时运行。检查标签、主分支、上一个版本和签名后，使用同一份更新说明创建草稿。附件 `fastTv-standard.apk` 的大小和 GitHub SHA-256 均匹配后才公开。
- 公开后复查 latest、主分支版本及双语日志，从 Release 和标签下的备用地址下载 APK 并比较 SHA-256。jsDelivr 限制单文件大小为 20 MB，超限时只核对该标签的 CDN 版本文件，安装包仍须通过前两处下载校验。等待工作流变绿后再宣布成功。可在对应的发布提交上用 `python tools/release_fasttv.py verify` 独立复查当前最新版。
- 若原子推送中断，先核实本地版本和标签，再重试 `git push --atomic origin main refs/tags/v1.0.15`。若工作流因网络或缓存失败，在 Actions 重跑同一次任务。流程会复用匹配的草稿、附件或已公开的版本，不会覆盖不同内容。公开后下载校验失败会标记任务失败，保留已公开的文件供检查。
- 向 main 推送发布脚本或工作流的修复会只读复查已发布版本，不会修改标签或附件。
- 如果标签推送后没有出现任务，或只修复了发布工具，可以在 Publish FastTV 的 Run workflow 中选择 main。任务会读取当前版本对应的原标签，确认该标签位于当前提交历史中，并核对 app 和 download 下的全部内容都未改变。
