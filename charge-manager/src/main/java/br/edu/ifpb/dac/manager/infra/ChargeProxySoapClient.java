package br.edu.ifpb.dac.manager.infra;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.Node;
import org.w3c.dom.NodeList;
import org.xml.sax.InputSource;

import javax.xml.parsers.DocumentBuilderFactory;
import java.io.StringReader;
import java.math.BigDecimal;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.HashMap;
import java.util.Map;

@Component
public class ChargeProxySoapClient {

    private static final String NAMESPACE = "http://soap.proxy.dac.ifpb.edu.br/";

    private final String soapUrl;
    private final HttpClient httpClient;

    public ChargeProxySoapClient(
            @Value("${charge-proxy.soap-url:http://charge-proxy:8082/ws/charge-proxy}") String soapUrl
    ) {
        this.soapUrl = soapUrl;
        this.httpClient = HttpClient.newBuilder()
                .version(HttpClient.Version.HTTP_1_1)
                .connectTimeout(Duration.ofSeconds(5))
                .build();
    }

    public ClienteSoapResponse criarCliente(String nome, String email, String cpf) {
        String body = """
                <soap:criarCliente>
                  <nome>%s</nome>
                  <email>%s</email>
                  <cpf>%s</cpf>
                </soap:criarCliente>
                """.formatted(escapeXml(nome), escapeXml(email), escapeXml(cpf));

        Map<String, String> fields = chamar(body);
        return new ClienteSoapResponse(
                fields.get("id"),
                fields.get("nome"),
                fields.get("email"),
                fields.get("cpf")
        );
    }

    public CobrancaSoapResponse criarCobrancaPix(
            String customerId,
            BigDecimal valor,
            String vencimento,
            String descricao
    ) {
        StringBuilder sb = new StringBuilder();
        sb.append("<soap:criarCobrancaPix>");
        sb.append("<customerId>").append(escapeXml(customerId)).append("</customerId>");
        sb.append("<valor>").append(valor.toPlainString()).append("</valor>");
        if (vencimento != null && !vencimento.isBlank()) {
            sb.append("<vencimento>").append(escapeXml(vencimento)).append("</vencimento>");
        }
        if (descricao != null && !descricao.isBlank()) {
            sb.append("<descricao>").append(escapeXml(descricao)).append("</descricao>");
        }
        sb.append("</soap:criarCobrancaPix>");

        Map<String, String> fields = chamar(sb.toString());
        String valorStr = fields.get("valor");
        BigDecimal valorResp = (valorStr == null || valorStr.isBlank()) ? null : new BigDecimal(valorStr);

        return new CobrancaSoapResponse(
                fields.get("id"),
                fields.get("status"),
                valorResp,
                fields.get("vencimento"),
                fields.get("invoiceUrl"),
                fields.get("pixPayload"),
                fields.get("pixEncodedImage")
        );
    }

    public CancelamentoSoapResponse cancelarCobranca(String paymentId) {
        String body = """
                <soap:cancelarCobranca>
                  <paymentId>%s</paymentId>
                </soap:cancelarCobranca>
                """.formatted(escapeXml(paymentId));

        Map<String, String> fields = chamar(body);
        return new CancelamentoSoapResponse(
                fields.get("id"),
                "true".equalsIgnoreCase(fields.get("cancelado"))
        );
    }

    private Map<String, String> chamar(String soapBodyXml) {
        String envelope = """
                <soapenv:Envelope xmlns:soapenv="http://schemas.xmlsoap.org/soap/envelope/" xmlns:soap="%s">
                  <soapenv:Header/>
                  <soapenv:Body>
                    %s
                  </soapenv:Body>
                </soapenv:Envelope>
                """.formatted(NAMESPACE, soapBodyXml);

        try {
            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create(soapUrl))
                    .timeout(Duration.ofSeconds(15))
                    .header("Content-Type", "text/xml; charset=utf-8")
                    .header("SOAPAction", "\"\"")
                    .POST(HttpRequest.BodyPublishers.ofString(envelope, StandardCharsets.UTF_8))
                    .build();

            HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
            String xml = response.body() == null ? "" : response.body();

            if (xml.isBlank()) {
                throw new RuntimeException("Resposta SOAP vazia do charge-proxy (HTTP " + response.statusCode() + ").");
            }

            return parseReturnFields(xml, response.statusCode());
        } catch (RuntimeException ex) {
            throw ex;
        } catch (Exception ex) {
            throw new RuntimeException("Erro ao chamar SOAP do charge-proxy em " + soapUrl + ": " + ex.getMessage(), ex);
        }
    }

    private Map<String, String> parseReturnFields(String xml, int statusCode) throws Exception {
        DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
        factory.setNamespaceAware(true);
        factory.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);

        Document doc = factory.newDocumentBuilder().parse(new InputSource(new StringReader(xml)));

        NodeList faults = doc.getElementsByTagNameNS("*", "faultstring");
        if (faults.getLength() > 0) {
            throw new RuntimeException("SOAP Fault do charge-proxy: " + faults.item(0).getTextContent());
        }
        if (statusCode >= 400) {
            throw new RuntimeException("Erro HTTP " + statusCode + " na chamada SOAP ao charge-proxy: " + xml);
        }

        NodeList returns = doc.getElementsByTagNameNS("*", "return");
        if (returns.getLength() == 0) {
            throw new RuntimeException("Resposta SOAP sem elemento <return>: " + xml);
        }

        Map<String, String> result = new HashMap<>();
        NodeList children = returns.item(0).getChildNodes();
        for (int i = 0; i < children.getLength(); i++) {
            Node node = children.item(i);
            if (node.getNodeType() == Node.ELEMENT_NODE) {
                Element el = (Element) node;
                String name = el.getLocalName() != null ? el.getLocalName() : el.getNodeName();
                result.put(name, el.getTextContent());
            }
        }
        return result;
    }

    private String escapeXml(String value) {
        if (value == null) {
            return "";
        }
        return value
                .replace("&", "&amp;")
                .replace("<", "&lt;")
                .replace(">", "&gt;")
                .replace("\"", "&quot;")
                .replace("'", "&apos;");
    }

    public record ClienteSoapResponse(String id, String nome, String email, String cpf) {
    }

    public record CobrancaSoapResponse(
            String id,
            String status,
            BigDecimal valor,
            String vencimento,
            String invoiceUrl,
            String pixPayload,
            String pixEncodedImage
    ) {
    }

    public record CancelamentoSoapResponse(String id, boolean cancelado) {
    }
}
