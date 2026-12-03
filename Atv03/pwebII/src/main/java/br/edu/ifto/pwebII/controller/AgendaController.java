package br.edu.ifto.pwebII.controller;

import br.edu.ifto.pwebII.config.SecurityUtils;
import br.edu.ifto.pwebII.model.entity.Agenda;
import br.edu.ifto.pwebII.model.entity.Medico;
import br.edu.ifto.pwebII.model.entity.Pessoa;
import br.edu.ifto.pwebII.model.entity.StatusAgenda;
import br.edu.ifto.pwebII.model.jdbc.repository.RepositorioMedico;
import br.edu.ifto.pwebII.model.jdbc.repository.RepositorioPessoa;
import br.edu.ifto.pwebII.service.AgendaService;
import br.edu.ifto.pwebII.service.NegocioException;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.ModelMap;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.ModelAndView;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.time.LocalDate;
import java.time.LocalTime;

@Controller
@RequestMapping("agenda")
public class AgendaController {

    private final AgendaService agendaService;
    private final RepositorioMedico medicoRepository;
    private final RepositorioPessoa pessoaRepository;

    public AgendaController(AgendaService agendaService,
                            RepositorioMedico medicoRepository,
                            RepositorioPessoa pessoaRepository) {
        this.agendaService = agendaService;
        this.medicoRepository = medicoRepository;
        this.pessoaRepository = pessoaRepository;
    }

    @GetMapping("/disponiveis")
    public ModelAndView disponiveis(@RequestParam(required = false) Long medicoId,
                                    @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate data,
                                    ModelMap model,
                                    Authentication authentication) {
        Medico medicoLogado = obterMedicoLogadoSeApenasMedico(authentication);
        Long filtroMedicoId = (medicoLogado != null) ? medicoLogado.getId() : medicoId;

        model.addAttribute("agendas", agendaService.listarDisponiveis(filtroMedicoId, data));
        model.addAttribute("medicos", medicoLogado != null ? java.util.List.of(medicoLogado) : medicoRepository.medicos());
        model.addAttribute("medicoLogado", medicoLogado);
        model.addAttribute("medicoId", filtroMedicoId);
        model.addAttribute("data", data);
        return new ModelAndView("agenda/disponiveis", model);
    }

    @GetMapping("/list")
    public ModelAndView list(@RequestParam(required = false) Long medicoId,
                             @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate data,
                             @RequestParam(required = false) StatusAgenda status,
                             ModelMap model,
                             Authentication authentication) {
        Medico medicoLogado = obterMedicoLogadoSeApenasMedico(authentication);
        Long filtroMedicoId = (medicoLogado != null) ? medicoLogado.getId() : medicoId;

        model.addAttribute("agendas", agendaService.listarComFiltros(filtroMedicoId, data, status));
        model.addAttribute("medicos", medicoLogado != null ? java.util.List.of(medicoLogado) : medicoRepository.medicos());
        model.addAttribute("medicoLogado", medicoLogado);
        model.addAttribute("statusList", StatusAgenda.values());
        model.addAttribute("medicoId", filtroMedicoId);
        model.addAttribute("data", data);
        model.addAttribute("status", status);
        return new ModelAndView("agenda/list", model);
    }

    @GetMapping("/form")
    public ModelAndView form(ModelMap model, Authentication authentication) {
        Medico medicoLogado = obterMedicoLogadoSeApenasMedico(authentication);
        model.addAttribute("medicoLogado", medicoLogado);
        model.addAttribute("medicos", medicoLogado != null ? java.util.List.of(medicoLogado) : medicoRepository.medicos());
        return new ModelAndView("agenda/form", model);
    }

    @PostMapping("/save")
    public ModelAndView save(@RequestParam(required = false) Long medicoId,
                             @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate data,
                             @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.TIME) LocalTime horario,
                             ModelMap model,
                             Authentication authentication,
                             RedirectAttributes redirectAttributes) {
        Medico medicoLogado = obterMedicoLogadoSeApenasMedico(authentication);
        Long medicoAlvoId = (medicoLogado != null) ? medicoLogado.getId() : medicoId;

        try {
            agendaService.cadastrarDisponibilidade(medicoAlvoId, data, horario);
            redirectAttributes.addFlashAttribute("mensagemSucesso",
                    "Disponibilidade cadastrada na agenda com sucesso!");
            return new ModelAndView("redirect:/agenda/list");
        } catch (NegocioException ex) {
            model.addAttribute("mensagemErro", ex.getMessage());
            model.addAttribute("medicoLogado", medicoLogado);
            model.addAttribute("medicos", medicoRepository.medicos());
            model.addAttribute("medicoId", medicoAlvoId);
            model.addAttribute("data", data);
            model.addAttribute("horario", horario);
            return new ModelAndView("agenda/form", model);
        }
    }

    @PostMapping("/remove/{id}")
    public ModelAndView remove(@PathVariable Long id,
                               Authentication authentication,
                               RedirectAttributes redirectAttributes) {
        Medico medicoLogado = obterMedicoLogadoSeApenasMedico(authentication);
        Long medicoAutenticadoId = (medicoLogado != null) ? medicoLogado.getId() : null;

        try {
            agendaService.removerDisponibilidade(id, medicoAutenticadoId);
            redirectAttributes.addFlashAttribute("mensagemSucesso", "Horário removido da agenda com sucesso.");
        } catch (NegocioException ex) {
            redirectAttributes.addFlashAttribute("mensagemErro", ex.getMessage());
        }
        return new ModelAndView("redirect:/agenda/list");
    }

    private Medico obterMedicoLogadoSeApenasMedico(Authentication authentication) {
        if (authentication != null && SecurityUtils.hasRole(authentication, "MEDICO")
                && !SecurityUtils.hasAnyRole(authentication, "ADMIN", "SECRETARIO")) {
            Pessoa pessoa = pessoaRepository.buscarPorUsuario(authentication.getName());
            if (pessoa instanceof Medico medico) {
                return medico;
            }
        }
        return null;
    }
}
