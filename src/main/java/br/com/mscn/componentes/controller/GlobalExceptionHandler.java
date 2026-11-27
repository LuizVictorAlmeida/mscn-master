package br.com.mscn.componentes.controller;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

/**
 * Intercepta exceções de integridade e validação nos controllers para exibir
 * mensagens amigáveis ao usuário em vez de páginas de erro genéricas.
 */
@ControllerAdvice
public class GlobalExceptionHandler {

    @ExceptionHandler(DataIntegrityViolationException.class)
    public String handleDataIntegrity(RedirectAttributes redirect) {
        redirect.addFlashAttribute("erro", "Operação não concluída: verifique se há código duplicado ou vínculos ativos.");
        return "redirect:/componentes";
    }

    @ExceptionHandler(IllegalArgumentException.class)
    public String handleIllegalArgument(IllegalArgumentException ex, RedirectAttributes redirect) {
        redirect.addFlashAttribute("erro", ex.getMessage());
        return "redirect:/componentes";
    }
}
