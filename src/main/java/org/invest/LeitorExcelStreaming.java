package org.invest;

import org.apache.poi.openxml4j.opc.OPCPackage;
import org.apache.poi.openxml4j.opc.PackageAccess;
import org.apache.poi.ss.usermodel.DataFormatter;
import org.apache.poi.ss.usermodel.DateUtil;
import org.apache.poi.ss.util.CellReference;
import org.apache.poi.util.XMLHelper;
import org.apache.poi.xssf.eventusermodel.XSSFReader;
import org.apache.poi.xssf.eventusermodel.XSSFSheetXMLHandler;
import org.apache.poi.xssf.usermodel.XSSFComment;
import org.xml.sax.InputSource;
import org.xml.sax.XMLReader;

import java.io.File;
import java.io.InputStream;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;

public class LeitorExcelStreaming {

    public static void percorrer(
            String caminho,
            Consumer<List<String>> processar
    ) throws Exception {

        try (OPCPackage pacote = OPCPackage.open(
                new File(caminho),
                PackageAccess.READ
        )) {
            XSSFReader leitor = new XSSFReader(pacote);
            leitor.setUseReadOnlySharedStringsTable(true);

            var planilhas = leitor.getSheetsData();

            if (!planilhas.hasNext()) {
                throw new IllegalArgumentException(
                        "O arquivo não possui planilhas."
                );
            }

            // Mantém datas em yyyy-MM-dd e números sem separadores de milhar.
            DataFormatter formatador = new DataFormatter(Locale.ROOT) {
                @Override
                public String formatRawCellContents(
                        double valor,
                        int indice,
                        String formato
                ) {
                    return formatRawCellContents(
                            valor, indice, formato, false
                    );
                }

                @Override
                public String formatRawCellContents(
                        double valor,
                        int indice,
                        String formato,
                        boolean usar1904
                ) {
                    if (DateUtil.isADateFormat(indice, formato)) {
                        return DateUtil.getLocalDateTime(valor, usar1904)
                                .toLocalDate()
                                .toString();
                    }

                    return BigDecimal.valueOf(valor)
                            .stripTrailingZeros()
                            .toPlainString();
                }
            };

            var manipulador =
                    new XSSFSheetXMLHandler.SheetContentsHandler() {

                private List<String> linha;

                @Override
                public void startRow(int numeroLinha) {
                    linha = new ArrayList<>(
                            Collections.nCopies(7, "")
                    );
                }

                @Override
                public void cell(
                        String referencia,
                        String valor,
                        XSSFComment comentario
                ) {
                    int coluna = new CellReference(referencia).getCol();

                    if (coluna < 7) {
                        linha.set(coluna, valor);
                    }
                }

                @Override
                public void endRow(int numeroLinha) {
                    // Ignora o cabeçalho e linhas vazias.
                    if (numeroLinha > 0
                            && linha.stream().anyMatch(
                                    valor -> !valor.isBlank()
                    )) {
                        processar.accept(linha);
                    }
                }

                @Override
                public void headerFooter(
                        String texto,
                        boolean cabecalho,
                        String identificador
                ) {
                }
            };

            XMLReader parser = XMLHelper.newXMLReader();

            parser.setContentHandler(
                    new XSSFSheetXMLHandler(
                            leitor.getStylesTable(),
                            null,
                            leitor.getSharedStringsTable(),
                            manipulador,
                            formatador,
                            false
                    )
            );

            // Lê somente a primeira planilha, como no código anterior.
            try (InputStream planilha = planilhas.next()) {
                parser.parse(new InputSource(planilha));
            }
        }
    }
}
