package com.sensei.app.dtos;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

@Data
@Schema(description = "Resultado da transcrição retornado pela OpenAI.")
public class ResponseTranscribeDTO {
    @Schema(description = "Texto transcrito.")
    private final String text;
    @Schema(description = "Informações de consumo repassadas pela OpenAI (podem ser nulas).")
    private final Object usage;

    public ResponseTranscribeDTO(String text, Object usage) {
        this.text = text;
        this.usage = usage;
    }
}
