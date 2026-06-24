import org.apache.pdfbox.io.MemoryUsageSetting;
import org.apache.pdfbox.multipdf.PDFMergerUtility;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.common.PDRectangle;
import org.apache.pdfbox.pdmodel.font.PDFont;
import org.apache.pdfbox.pdmodel.font.PDType0Font;
import org.apache.pdfbox.pdmodel.font.PDType1Font;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;

public class PdfMerger {

    private static final float A4_WIDTH = 595f;
    private static final float A4_HEIGHT = 842f;
    private static final float MARGIN_LEFT = 50f;
    private static final float MARGIN_RIGHT = 50f;
    private static final float MARGIN_TOP = 50f;
    private static final float MARGIN_BOTTOM = 50f;

    public static void main(String[] args) {
        if (args.length == 0) {
            System.out.println("用法: java -jar pdf-merger.jar <PDF目录>");
            System.exit(1);
        }

        File dir = new File(args[0]);
        if (!dir.exists() || !dir.isDirectory()) {
            System.err.println("目录不存在: " + args[0]);
            System.exit(1);
        }

        List<File> allPdfFiles = new ArrayList<>();
        collectPdfFiles(dir, dir, allPdfFiles);

        File outputFile = new File(dir, "merged.pdf").getAbsoluteFile();
        File tocFile = new File(dir, "_toc.pdf").getAbsoluteFile();

        allPdfFiles.removeIf(f -> {
            try {
                return f.getCanonicalFile().equals(outputFile.getCanonicalFile())
                    || f.getCanonicalFile().equals(tocFile.getCanonicalFile());
            } catch (IOException e) {
                return false;
            }
        });

        if (allPdfFiles.isEmpty()) {
            System.err.println("目录及子目录下没有 PDF 文件");
            System.exit(1);
        }

        File[] pdfFiles = allPdfFiles.toArray(new File[0]);
        Arrays.sort(pdfFiles, Comparator.comparing(File::getName));

        System.out.println("找到 " + pdfFiles.length + " 个 PDF 文件（含子目录），按文件名排序：");
        for (int i = 0; i < pdfFiles.length; i++) {
            String relativePath = dir.toURI().relativize(pdfFiles[i].toURI()).getPath();
            System.out.printf("  %3d. %s%n", i + 1, relativePath);
        }

        try {
            List<int[]> pageRanges = countPages(pdfFiles);

            generateTocPdf(pdfFiles, pageRanges, dir, tocFile.getAbsolutePath());

            PDFMergerUtility merger = new PDFMergerUtility();
            merger.addSource(tocFile);
            for (File f : pdfFiles) {
                merger.addSource(f);
            }
            merger.setDestinationFileName(outputFile.getAbsolutePath());
            merger.mergeDocuments(MemoryUsageSetting.setupMainMemoryOnly());

            addPageNumbers(outputFile.getAbsolutePath());

            tocFile.delete();
            System.out.println("\n合并完成 → " + outputFile.getAbsolutePath());
        } catch (IOException e) {
            System.err.println("合并失败: " + e.getMessage());
            e.printStackTrace();
            System.exit(1);
        }
    }

    private static void collectPdfFiles(File root, File current, List<File> result) {
        File[] files = current.listFiles();
        if (files == null) return;
        for (File f : files) {
            if (f.isDirectory()) {
                collectPdfFiles(root, f, result);
            } else if (f.getName().toLowerCase().endsWith(".pdf")) {
                result.add(f);
            }
        }
    }

    private static List<int[]> countPages(File[] pdfFiles) throws IOException {
        List<int[]> pageRanges = new ArrayList<>();
        int currentPage = 0;
        for (File f : pdfFiles) {
            int pages;
            try (PDDocument doc = PDDocument.load(f)) {
                pages = doc.getNumberOfPages();
            }
            pageRanges.add(new int[]{currentPage, currentPage + pages - 1});
            currentPage += pages;
        }
        return pageRanges;
    }

    private static void generateTocPdf(File[] pdfFiles, List<int[]> pageRanges,
            File rootDir, String tocPath) throws IOException {
        try (PDDocument doc = new PDDocument()) {
            PDFont cjk = loadCjkFont(doc);

            float lineHeight = 18f;
            float usableWidth = A4_WIDTH - MARGIN_LEFT - MARGIN_RIGHT;
            float colNo = 40f;
            float colRange = 80f;
            float colName = usableWidth - colNo - colRange;
            float[] colX = {MARGIN_LEFT, MARGIN_LEFT + colNo, MARGIN_LEFT + colNo + colName};
            String[] headers = {"序号", "文件名", "页码范围"};

            int fileIndex = 0;
            int pageNum = 0;
            float bodyTop = A4_HEIGHT - MARGIN_TOP - 30f;
            float headerHeight = lineHeight + 8f;

            while (fileIndex < pdfFiles.length) {
                PDPage page = new PDPage(PDRectangle.A4);
                doc.addPage(page);
                pageNum++;

                try (PDPageContentStream cs = new PDPageContentStream(doc, page)) {
                    float y = A4_HEIGHT - MARGIN_TOP;

                    if (pageNum == 1) {
                        cs.beginText();
                        cs.setFont(cjk, 16);
                        float tw = cjk.getStringWidth("目  录") / 1000f * 16f;
                        cs.newLineAtOffset((A4_WIDTH - tw) / 2f, y);
                        cs.showText("目  录");
                        cs.endText();
                    }

                    y -= 30f;
                    float headerY = y - 3f;

                    cs.setLineWidth(0.5f);
                    cs.moveTo(MARGIN_LEFT, headerY);
                    cs.lineTo(A4_WIDTH - MARGIN_RIGHT, headerY);
                    cs.stroke();
                    cs.moveTo(MARGIN_LEFT, headerY - lineHeight);
                    cs.lineTo(A4_WIDTH - MARGIN_RIGHT, headerY - lineHeight);
                    cs.stroke();

                    for (int h = 0; h < headers.length; h++) {
                        cs.beginText();
                        cs.setFont(cjk, 9);
                        cs.newLineAtOffset(colX[h] + 3f, headerY - 12f);
                        cs.showText(headers[h]);
                        cs.endText();
                    }

                    y = headerY - lineHeight - 10f;

                    while (fileIndex < pdfFiles.length && y >= MARGIN_BOTTOM + lineHeight) {
                        int[] range = pageRanges.get(fileIndex);
                        int start = range[0] + 2;
                        int end = range[1] + 2;

                        String num = String.valueOf(fileIndex + 1);
                        String fullName = pdfFiles[fileIndex].getName();
                        String fileName = fullName.replaceAll("\\.pdf$", "");
                        String pageRange = start + "-" + end;

                        cs.beginText();
                        cs.setFont(cjk, 8);
                        cs.newLineAtOffset(colX[0] + 3f, y);
                        cs.showText(num);
                        cs.endText();

                        float maxNameWidth = colName - 6f;
                        float nameWidth = cjk.getStringWidth(fileName) / 1000f * 8f;
                        String displayName = nameWidth <= maxNameWidth
                                ? fileName : truncateText(fileName, cjk, 8, maxNameWidth);
                        cs.beginText();
                        cs.newLineAtOffset(colX[1] + 3f, y);
                        cs.showText(displayName);
                        cs.endText();

                        cs.beginText();
                        cs.newLineAtOffset(colX[2] + 3f, y);
                        cs.showText(pageRange);
                        cs.endText();

                        y -= lineHeight;
                        fileIndex++;
                    }
                }
            }
            doc.save(tocPath);
        }
    }

    private static PDFont loadCjkFont(PDDocument doc) throws IOException {
        String[] paths = {
            "C:\\Windows\\Fonts\\simhei.ttf",
            "C:\\Windows\\Fonts\\simsun.ttc,0",
            "C:\\Windows\\Fonts\\msyh.ttc,0",
            "/usr/share/fonts/truetype/wqy/wqy-zenhei.ttc",
            "/usr/share/fonts/truetype/droid/DroidSansFallbackFull.ttf",
            "/System/Library/Fonts/PingFang.ttc",
        };
        for (String path : paths) {
            File f = new File(path);
            if (f.exists()) {
                return PDType0Font.load(doc, f);
            }
        }
        throw new IOException("未找到中文字体，请安装宋体/黑体/微软雅黑");
    }

    private static String truncateText(String text, PDFont font, float fontSize,
            float maxWidth) throws IOException {
        float width = font.getStringWidth(text) / 1000f * fontSize;
        if (width <= maxWidth) return text;
        for (int i = text.length() - 1; i > 0; i--) {
            String sub = text.substring(0, i) + "...";
            if (font.getStringWidth(sub) / 1000f * fontSize <= maxWidth) return sub;
        }
        return "...";
    }

    private static void addPageNumbers(String pdfPath) throws IOException {
        File file = new File(pdfPath);
        try (PDDocument doc = PDDocument.load(file)) {
            int totalPages = doc.getNumberOfPages();
            for (int i = 0; i < totalPages; i++) {
                PDPage page = doc.getPage(i);
                PDRectangle box = page.getMediaBox();

                try (PDPageContentStream cs = new PDPageContentStream(
                        doc, page, PDPageContentStream.AppendMode.APPEND, true)) {
                    cs.beginText();
                    cs.setFont(PDType1Font.HELVETICA, 9);
                    String text = (i + 1) + " / " + totalPages;
                    float textWidth = PDType1Font.HELVETICA.getStringWidth(text) / 1000f * 9f;
                    float x = (box.getWidth() - textWidth) / 2f;
                    float y = 28f;
                    cs.newLineAtOffset(x, y);
                    cs.showText(text);
                    cs.endText();
                }
            }
            doc.save(file);
        }
    }
}
