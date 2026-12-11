package com.digitalmoneyhouse.account.service;

import com.digitalmoneyhouse.account.dto.ActivityResponse;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

public final class ReceiptPdf {

    private ReceiptPdf() {
    }

    public static byte[] write(ActivityResponse detail) {
        String stream = content(detail);
        byte[] streamBytes = stream.getBytes(StandardCharsets.ISO_8859_1);
        StringBuilder pdf = new StringBuilder();
        List<Integer> offsets = new ArrayList<>();
        pdf.append("%PDF-1.4\n");
        offsets.add(pdf.length());
        pdf.append("1 0 obj << /Type /Catalog /Pages 2 0 R >> endobj\n");
        offsets.add(pdf.length());
        pdf.append("2 0 obj << /Type /Pages /Kids [3 0 R] /Count 1 >> endobj\n");
        offsets.add(pdf.length());
        pdf.append("3 0 obj << /Type /Page /Parent 2 0 R /MediaBox [0 0 595 842] "
                + "/Contents 4 0 R /Resources << /Font << /F1 5 0 R >> >> >> endobj\n");
        offsets.add(pdf.length());
        pdf.append("4 0 obj << /Length ").append(streamBytes.length).append(" >> stream\n");
        pdf.append(stream).append("\nendstream endobj\n");
        offsets.add(pdf.length());
        pdf.append("5 0 obj << /Type /Font /Subtype /Type1 /BaseFont /Helvetica >> endobj\n");
        int xref = pdf.length();
        pdf.append("xref\n0 6\n0000000000 65535 f \n");
        for (int offset : offsets) {
            pdf.append(String.format("%010d 00000 n \n", offset));
        }
        pdf.append("trailer << /Size 6 /Root 1 0 R >>\nstartxref\n").append(xref).append("\n%%EOF");
        return pdf.toString().getBytes(StandardCharsets.ISO_8859_1);
    }

    private static String content(ActivityResponse detail) {
        String[] lines = {
                "Comprobante Digital Money House",
                "Id: " + detail.id(),
                "Cuenta: " + detail.accountId(),
                "Fecha: " + detail.date(),
                "Tipo: " + detail.type(),
                "Monto: " + detail.amount(),
                "Detalle: " + text(detail.description()),
                "Tarjeta: " + text(detail.cardId()),
                "Origen CVU: " + text(detail.originCvu()),
                "Origen alias: " + text(detail.originAlias()),
                "Destino CVU/CBU: " + text(detail.destinationCvu()),
                "Destino alias: " + text(detail.destinationAlias()),
                "Titular destino: " + text(detail.holder())
        };
        StringBuilder content = new StringBuilder("BT\n/F1 12 Tf\n50 780 Td\n14 TL\n");
        for (String line : lines) {
            content.append("(").append(escape(line)).append(") '\n");
        }
        content.append("ET");
        return content.toString();
    }

    private static String text(Object value) {
        return value == null ? "-" : value.toString();
    }

    private static String escape(String value) {
        StringBuilder escaped = new StringBuilder();
        for (int index = 0; index < value.length(); index++) {
            char character = value.charAt(index);
            if (character == '\\' || character == '(' || character == ')') {
                escaped.append('\\').append(character);
            } else if (character < 128) {
                escaped.append(character);
            } else {
                escaped.append('?');
            }
        }
        return escaped.toString();
    }
}
