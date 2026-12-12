package br.com.plataformabarbearias.config.web;

import java.util.List;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.http.converter.HttpMessageNotReadableException;

@RestControllerAdvice
public class TratamentoErrosApi {

    @ExceptionHandler(ResponseStatusException.class)
    ResponseEntity<ProblemDetail> tratarStatus(ResponseStatusException exception) {
        HttpStatusCode status = exception.getStatusCode();
        String detalhe = exception.getReason() == null ? "A operação não pôde ser concluída"
                : exception.getReason();
        return resposta(status, HttpStatus.valueOf(status.value()).getReasonPhrase(), detalhe);
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    ResponseEntity<ProblemDetail> tratarValidacao(MethodArgumentNotValidException exception) {
        ProblemDetail problema = ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST,
                "Um ou mais campos são inválidos");
        problema.setTitle("Requisição inválida");
        List<Map<String, String>> erros = exception.getBindingResult().getFieldErrors().stream()
                .map(erro -> Map.of("campo", erro.getField(), "mensagem", "Valor inválido"))
                .toList();
        problema.setProperty("erros", erros);
        return ResponseEntity.badRequest().contentType(MediaType.APPLICATION_PROBLEM_JSON).body(problema);
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    ResponseEntity<ProblemDetail> tratarFormato(HttpMessageNotReadableException exception) {
        return resposta(HttpStatus.BAD_REQUEST, "Requisição inválida", "O corpo da requisição não pôde ser lido");
    }

    @ExceptionHandler(AccessDeniedException.class)
    ResponseEntity<ProblemDetail> tratarAcessoNegado(AccessDeniedException exception) {
        return resposta(HttpStatus.FORBIDDEN, "Acesso negado", "Você não tem permissão para esta operação");
    }

    private ResponseEntity<ProblemDetail> resposta(HttpStatusCode status, String titulo, String detalhe) {
        ProblemDetail problema = ProblemDetail.forStatusAndDetail(status, detalhe);
        problema.setTitle(titulo);
        return ResponseEntity.status(status).contentType(MediaType.APPLICATION_PROBLEM_JSON).body(problema);
    }
}
