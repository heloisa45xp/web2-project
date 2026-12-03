package br.edu.ifto.pwebII.controller;

import br.edu.ifto.pwebII.config.SecurityUtils;
import br.edu.ifto.pwebII.model.entity.*;
import br.edu.ifto.pwebII.model.jdbc.repository.RepositorioMedico;
import br.edu.ifto.pwebII.model.jdbc.repository.RepositorioPaciente;
import br.edu.ifto.pwebII.model.jdbc.repository.RepositorioPessoa;
import br.edu.ifto.pwebII.service.AgendaService;
import br.edu.ifto.pwebII.service.AgendamentoService;
import br.edu.ifto.pwebII.service.NegocioException;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.ModelMap;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.ModelAndView;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.time.LocalDate;

@Controller
@RequestMapping("agendamento")
public class AgendamentoController {

    private final AgendamentoService agendamentoService;
    private final AgendaService agendaService;
    private final RepositorioPaciente pacienteRepository;
    private final RepositorioMedico medicoRepository;
    private final RepositorioPessoa pessoaRepository;

    public AgendamentoController(AgendamentoService agendamentoService,
                                 AgendaService agendaService,
                                 RepositorioPaciente pacienteRepository,
                                 RepositorioMedico medicoRepository,
                                 RepositorioPessoa pessoaRepository) {
        this.agendamentoService = agendamentoService;
        this.agendaService = agendaService;
        this.pacienteRepository = pacienteRepository;
        this.medicoRepository = medicoRepository;
        this.pessoaRepository = pessoaRepository;
    }

    @GetMapping("/agendar/{agendaId}")
    public ModelAndView formAgendar(@PathVariable Long agendaId,
                                    ModelMap model,
                                    Authentication authentication,
                                    RedirectAttributes redirectAttributes) {
        Agenda agenda = agendaService.buscarPorId(agendaId);
        if (agenda == null) {
            redirectAttributes.addFlashAttribute("mensagemErro", "Horário da agenda não encontrado.");
            return new ModelAndView("redirect:/agenda/disponiveis");
        }
        if (!agenda.isDisponivel()) {
            redirectAttributes.addFlashAttribute("mensagemErro", "Este horário já foi reservado por outro paciente.");
            return new ModelAndView("redirect:/agenda/disponiveis");
        }

        Paciente pacienteLogado = obterPacienteLogadoSeApenasPaciente(authentication);
        if (pacienteLogado != null) {
            model.addAttribute("pacienteLogado", pacienteLogado);
        } else {
            model.addAttribute("pacientes", pacienteRepository.pacientes());
        }

        model.addAttribute("agenda", agenda);
        return new ModelAndView("agendamento/form", model);
    }

    @PostMapping("/agendar")
    public ModelAndView agendar(@RequestParam Long agendaId,
                                @RequestParam(required = false) Long pacienteId,
                                @RequestParam(required = false) String observacao,
                                Authentication authentication,
                                RedirectAttributes redirectAttributes) {
        Paciente pacienteLogado = obterPacienteLogadoSeApenasPaciente(authentication);
        Long pacienteAlvoId = (pacienteLogado != null) ? pacienteLogado.getId() : pacienteId;

        try {
            agendamentoService.realizarAgendamento(agendaId, pacienteAlvoId, observacao);
            redirectAttributes.addFlashAttribute("mensagemSucesso",
                    "Agendamento realizado com sucesso! Compareça à clínica na data e horário marcados.");
            return new ModelAndView(pacienteLogado != null
                    ? "redirect:/agendamento/meus-agendamentos"
                    : "redirect:/agendamento/list");
        } catch (NegocioException ex) {
            redirectAttributes.addFlashAttribute("mensagemErro", ex.getMessage());
            Agenda agenda = agendaService.buscarPorId(agendaId);
            if (agenda != null && agenda.isDisponivel()) {
                return new ModelAndView("redirect:/agendamento/agendar/" + agendaId);
            }
            return new ModelAndView("redirect:/agenda/disponiveis");
        }
    }

    @GetMapping("/list")
    public ModelAndView list(@RequestParam(required = false) Long medicoId,
                             @RequestParam(required = false) String nomePaciente,
                             @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate data,
                             @RequestParam(required = false) StatusAgendamento status,
                             ModelMap model,
                             Authentication authentication) {
        Medico medicoLogado = obterMedicoLogadoSeApenasMedico(authentication);
        Long filtroMedicoId = (medicoLogado != null) ? medicoLogado.getId() : medicoId;

        model.addAttribute("agendamentos",
                agendamentoService.listarComFiltros(filtroMedicoId, null, nomePaciente, data, status));
        model.addAttribute("medicos", medicoLogado != null ? java.util.List.of(medicoLogado) : medicoRepository.medicos());
        model.addAttribute("medicoLogado", medicoLogado);
        model.addAttribute("statusList", StatusAgendamento.values());
        model.addAttribute("medicoId", filtroMedicoId);
        model.addAttribute("nomePaciente", nomePaciente);
        model.addAttribute("data", data);
        model.addAttribute("status", status);
        return new ModelAndView("agendamento/list", model);
    }

    @GetMapping("/meus-agendamentos")
    public ModelAndView meusAgendamentos(@RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate data,
                                         @RequestParam(required = false) StatusAgendamento status,
                                         ModelMap model,
                                         Authentication authentication) {
        Paciente pacienteLogado = obterPacienteLogadoSeApenasPaciente(authentication);
        if (pacienteLogado == null) {
            if (SecurityUtils.hasAnyRole(authentication, "ADMIN", "SECRETARIO", "MEDICO")) {
                return new ModelAndView("redirect:/agendamento/list");
            }
            return new ModelAndView("redirect:/");
        }

        model.addAttribute("paciente", pacienteLogado);
        model.addAttribute("agendamentos",
                agendamentoService.listarComFiltros(null, pacienteLogado.getId(), null, data, status));
        model.addAttribute("statusList", StatusAgendamento.values());
        model.addAttribute("data", data);
        model.addAttribute("status", status);
        return new ModelAndView("agendamento/meus-agendamentos", model);
    }

    @GetMapping("/confirmar/{id}")
    public ModelAndView formConfirmar(@PathVariable Long id,
                                      ModelMap model,
                                      RedirectAttributes redirectAttributes) {
        Agendamento agendamento = agendamentoService.buscarPorId(id);
        if (agendamento == null) {
            redirectAttributes.addFlashAttribute("mensagemErro", "Agendamento não encontrado.");
            return new ModelAndView("redirect:/agendamento/list");
        }
        if (agendamento.getStatus() != StatusAgendamento.AGENDADO) {
            redirectAttributes.addFlashAttribute("mensagemErro",
                    "Somente agendamentos com situação AGENDADO podem ter a presença confirmada.");
            return new ModelAndView("redirect:/agendamento/list");
        }
        model.addAttribute("agendamento", agendamento);
        return new ModelAndView("agendamento/confirmar", model);
    }

    @PostMapping("/confirmar/{id}")
    public ModelAndView confirmar(@PathVariable Long id,
                                  @RequestParam(required = false) Double valor,
                                  @RequestParam(required = false) String observacao,
                                  RedirectAttributes redirectAttributes) {
        try {
            Consulta consulta = agendamentoService.confirmarPresenca(id, valor, observacao);
            redirectAttributes.addFlashAttribute("mensagemSucesso",
                    "Presença confirmada! Consulta #" + consulta.getId() + " registrada com sucesso.");
        } catch (NegocioException ex) {
            redirectAttributes.addFlashAttribute("mensagemErro", ex.getMessage());
        }
        return new ModelAndView("redirect:/agendamento/list");
    }

    @PostMapping("/cancelar/{id}")
    public ModelAndView cancelar(@PathVariable Long id,
                                 Authentication authentication,
                                 RedirectAttributes redirectAttributes) {
        Paciente pacienteLogado = obterPacienteLogadoSeApenasPaciente(authentication);
        Long pacienteAutenticadoId = (pacienteLogado != null) ? pacienteLogado.getId() : null;

        try {
            agendamentoService.cancelarAgendamento(id, pacienteAutenticadoId);
            redirectAttributes.addFlashAttribute("mensagemSucesso",
                    "Agendamento cancelado e horário liberado novamente na agenda.");
        } catch (NegocioException ex) {
            redirectAttributes.addFlashAttribute("mensagemErro", ex.getMessage());
        }

        return new ModelAndView(pacienteLogado != null
                ? "redirect:/agendamento/meus-agendamentos"
                : "redirect:/agendamento/list");
    }

    private Paciente obterPacienteLogadoSeApenasPaciente(Authentication authentication) {
        if (authentication != null && SecurityUtils.hasRole(authentication, "PACIENTE")
                && !SecurityUtils.hasAnyRole(authentication, "ADMIN", "SECRETARIO", "MEDICO")) {
            Pessoa pessoa = pessoaRepository.buscarPorUsuario(authentication.getName());
            if (pessoa instanceof Paciente paciente) {
                return paciente;
            }
        }
        return null;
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
