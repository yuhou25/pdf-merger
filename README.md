# PDF Merger

合并目录下所有 PDF（含子目录），按文件名排序，自动生成目录页和页脚页码。

## 功能

- 递归扫描目录及子目录下所有 `.pdf` 文件
- 按文件名排序合并
- 第一页生成目录（序号 / 文件名 / 页码范围），目录自动分页
- 每页页脚居中标注页码（`1 / N`）
- 输出到目录下的 `merged.pdf`

## 编译

```cmd
mvn clean package
```

生成 `target/pdf-merger-1.0-jar-with-dependencies.jar`（约 4MB）。

## 使用

```cmd
java -jar pdf-merger-1.0-jar-with-dependencies.jar <PDF目录>
```

示例：

```cmd
java -jar pdf-merger.jar D:\验收文档\pdf
```

## 输出示例

```
找到 61 个 PDF 文件（含子目录），按文件名排序：
    1. 01-验收报告/验收报告.pdf
    2. 02-审批文件/立项批复.pdf
    ...

合并完成 → D:\验收文档\pdf\merged.pdf
```

## 环境要求

- JDK 8+（已在 8/11/17/21 测试通过）
- Windows / Linux / macOS
- 系统需安装中文字体（黑体/宋体/微软雅黑），用于目录页中文显示

## 技术栈

- [Apache PDFBox 2.0.29](https://pdfbox.apache.org/) — PDF 操作
- Maven — 构建工具
- 纯 Java，无 GUI，命令行运行

## License

MIT
