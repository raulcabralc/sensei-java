package com.sensei.app.controller;

import com.sensei.app.config.ApiDocs;
import com.sensei.app.dtos.ResponseTranscribeDTO;
import com.sensei.app.dtos.SummarizeRequestDTO;
import com.sensei.app.security.AuthenticatedUser;
import com.sensei.app.service.OpenAiService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

/**
 * Operações que consomem a API da OpenAI: restritas a professores.
 */
@RestController
@RequestMapping("/ai")
@PreAuthorize("hasRole('TEACHER')")
@Tag(name = ApiDocs.TAG_AI)
@SecurityRequirement(name = ApiDocs.BEARER_AUTH)
public class OpenAiController {
    private final OpenAiService openAiService;

    public OpenAiController(OpenAiService openAiService) {
        this.openAiService = openAiService;
    }

    @PostMapping(value = "/transcribe", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @Operation(
            summary = "Transcrever áudio",
            description = "Somente `TEACHER`. Envia o arquivo de áudio à OpenAI (Whisper) e retorna o texto transcrito. "
                    + "Não cria material nem está vinculada a uma turma. Limite de upload: 25 MB por arquivo "
                    + "(26 MB por requisição). O formato do áudio não é validado pela API; formatos não suportados "
                    + "pela OpenAI resultam em 502. A autorização é verificada antes de qualquer chamada externa."
    )
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Transcrição concluída."),
            @ApiResponse(responseCode = "400", description = "Arquivo ausente, vazio ou requisição multipart inválida."),
            @ApiResponse(responseCode = "401", description = "Token ausente, inválido ou expirado."),
            @ApiResponse(responseCode = "403", description = "Usuário não é professor (a OpenAI não é chamada)."),
            @ApiResponse(responseCode = "413", description = "Arquivo acima do limite de upload."),
            @ApiResponse(responseCode = "415", description = "A requisição não é multipart/form-data."),
            @ApiResponse(responseCode = "502", description = "Falha, recusa ou timeout na comunicação com a OpenAI.")
    })
    public ResponseEntity<ResponseTranscribeDTO> transcribe(
            @Parameter(description = "Arquivo de áudio da aula (até 25 MB).")
            @RequestParam("file") MultipartFile file,
            @AuthenticationPrincipal AuthenticatedUser currentUser
    ) {
        return ResponseEntity.ok(this.openAiService.transcribeAudio(file, currentUser));
    }

    @PostMapping("/summarize")
    @Operation(
            summary = "Resumir aula e criar material",
            description = "Somente o professor responsável pela turma. A propriedade da turma é verificada **antes** de "
                    + "chamar a OpenAI; somente o campo `text` é enviado. O resumo gerado é salvo como material `BASIC` "
                    + "com status `WAITING` na turma informada e retornado como texto puro."
    )
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Resumo gerado e material criado.",
                    content = @Content(mediaType = MediaType.TEXT_PLAIN_VALUE, schema = @Schema(type = "string",
                            example = "Nesta aula foram apresentadas as frações e sua relação com os números decimais..."))),
            @ApiResponse(responseCode = "400", description = "`text` ou `classId` ausentes (ver `fieldErrors`)."),
            @ApiResponse(responseCode = "401", description = "Token ausente, inválido ou expirado."),
            @ApiResponse(responseCode = "403", description = "Usuário não é professor, ou `teacherId` informado é de outro professor."),
            @ApiResponse(responseCode = "404", description = "Turma inexistente ou pertencente a outro professor (a OpenAI não é chamada)."),
            @ApiResponse(responseCode = "502", description = "Falha, recusa, timeout ou resposta vazia da OpenAI (nenhum material é criado).")
    })
    public ResponseEntity<String> summarize(
            @Valid @RequestBody SummarizeRequestDTO summarizeDTO,
            @AuthenticationPrincipal AuthenticatedUser currentUser
    ) {
        // Somente o campo de texto é enviado à OpenAI (não a representação completa do DTO).
        return ResponseEntity.ok(this.openAiService.summarizeText(summarizeDTO, currentUser));
    }
}
