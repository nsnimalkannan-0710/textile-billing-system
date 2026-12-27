package com.textilebilling.invoice;

import com.textilebilling.model.Bill;
import com.textilebilling.model.InvoiceFormat;
import com.textilebilling.model.ShopSettings;
import java.awt.Desktop;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.print.PageFormat;
import java.awt.print.Paper;
import java.awt.print.Printable;
import java.awt.print.PrinterException;
import java.awt.print.PrinterJob;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.printing.PDFPageable;

/**
 * Prints A4 PDFs, thermal receipt PDFs, and monospace thermal receipts via Java Print Service.
 */
public class ReceiptPrinter {
    private final InvoiceGenerator invoiceGenerator;

    public ReceiptPrinter(InvoiceGenerator invoiceGenerator) {
        this.invoiceGenerator = invoiceGenerator;
    }

    public void openFile(Path file) {
        if (file == null || !Files.exists(file)) {
            throw new IllegalStateException("File not found: " + file);
        }
        if (!Desktop.isDesktopSupported()) {
            throw new IllegalStateException("Opening files automatically is not supported on this system.");
        }
        try {
            Desktop.getDesktop().open(file.toFile());
        } catch (IOException ex) {
            throw new IllegalStateException("Could not open file: " + ex.getMessage(), ex);
        }
    }

    public boolean printPdf(Path pdfFile, String jobName) {
        if (pdfFile == null || !Files.exists(pdfFile)) {
            throw new IllegalStateException("PDF invoice file not found: " + pdfFile);
        }
        try (PDDocument document = Loader.loadPDF(pdfFile.toFile())) {
            PrinterJob job = PrinterJob.getPrinterJob();
            job.setJobName(jobName);
            job.setPageable(new PDFPageable(document));
            if (job.printDialog()) {
                job.print();
                return true;
            }
            return false;
        } catch (IOException | PrinterException ex) {
            throw new IllegalStateException("Printing failed: " + ex.getMessage(), ex);
        }
    }

    public boolean printThermalText(Bill bill, ShopSettings settings, InvoiceFormat format) {
        int widthMm = format == InvoiceFormat.THERMAL_58MM ? 58 : 80;
        int chars = format == InvoiceFormat.THERMAL_58MM ? 32 : 44;
        List<String> lines = invoiceGenerator.buildThermalReceiptLines(bill, settings, chars);

        PrinterJob job = PrinterJob.getPrinterJob();
        job.setJobName("Receipt-" + bill.getInvoiceNumber());

        PageFormat pf = job.defaultPage();
        Paper paper = pf.getPaper();
        double widthPt = widthMm * 2.83465;
        double heightPt = Math.max(250, (lines.size() * 11.0) + 40.0);
        paper.setSize(widthPt, heightPt);
        paper.setImageableArea(4, 4, widthPt - 8, heightPt - 8);
        pf.setPaper(paper);

        Printable printable = (Graphics graphics, PageFormat pageFormat, int pageIndex) -> {
            if (pageIndex > 0) {
                return Printable.NO_SUCH_PAGE;
            }
            Graphics2D g2d = (Graphics2D) graphics;
            g2d.translate(pageFormat.getImageableX(), pageFormat.getImageableY());
            g2d.setFont(new Font(Font.MONOSPACED, Font.PLAIN, widthMm <= 58 ? 7 : 8));
            int y = 12;
            for (String line : lines) {
                g2d.drawString(line, 2, y);
                y += 10;
            }
            return Printable.PAGE_EXISTS;
        };

        job.setPrintable(printable, pf);
        try {
            if (job.printDialog()) {
                job.print();
                return true;
            }
            return false;
        } catch (PrinterException ex) {
            throw new IllegalStateException("Thermal printing failed: " + ex.getMessage(), ex);
        }
    }
}
