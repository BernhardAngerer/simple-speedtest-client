package at.bernhardangerer.speedtestclient.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.xml.bind.JAXBContext;
import jakarta.xml.bind.JAXBException;
import jakarta.xml.bind.Marshaller;

import java.io.StringWriter;
import java.nio.charset.StandardCharsets;

final class ResultOutput {
    private ResultOutput() {
    }

    static void printJson(final Object result, final ObjectMapper mapper) {
        try {
            write(mapper.writerWithDefaultPrettyPrinter().writeValueAsString(result) + System.lineSeparator());
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("Failed to serialize result to JSON: " + e.getMessage(), e);
        }
    }

    static void printXml(final Object result) {
        try {
            final Marshaller marshaller = JAXBContext.newInstance(result.getClass()).createMarshaller();
            marshaller.setProperty(Marshaller.JAXB_FORMATTED_OUTPUT, true);
            final StringWriter buffer = new StringWriter();
            marshaller.marshal(result, buffer);
            write(buffer.toString());
        } catch (JAXBException e) {
            throw new IllegalStateException("Failed to serialize result to XML: " + e.getMessage(), e);
        }
    }

    static void write(final String document) {
        System.out.writeBytes(document.getBytes(StandardCharsets.UTF_8));
    }
}
