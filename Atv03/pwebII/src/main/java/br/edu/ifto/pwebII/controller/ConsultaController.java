package br.edu.ifto.pwebII.controller;

import static br.edu.ifto.pwebII.config.SecurityUtils.redirectAfterOperation;

import br.edu.ifto.pwebII.config.SecurityUtils;
import br.edu.ifto.pwebII.model.entity.Consulta;
import br.edu.ifto.pwebII.model.entity.Medico;
import br.edu.ifto.pwebII.model.entity.Pessoa;
import br.edu.ifto.pwebII.model.jdbc.repository.RepositorioConsulta;
import br.edu.ifto.pwebII.model.jdbc.repository.RepositorioMedico;
import br.edu.ifto.pwebII.model.jdbc.repository.RepositorioPaciente;
import br.edu.ifto.pwebII.model.jdbc.repository.RepositorioPessoa;
import br.edu.ifto.pwebII.model.validation.Edicao;
import jakarta.transaction.Transactional;
import jakarta.validation.groups.Default;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.ModelMap;
import org.springframework.validation.BindingResult;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.ModelAndView;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.time.LocalDate;

@Controller
@RequestMapping("consulta")
public class ConsultaController {

    private final RepositorioConsulta repository;
    private final RepositorioPaciente pacienteRepository;
    private final RepositorioMedico medicoRepository;
    private final RepositorioPessoa pessoaRepository;

    public ConsultaController(RepositorioConsulta repository,
                              RepositorioPaciente pacienteRepository,
                              RepositorioMedico medicoRepository,
                              RepositorioPessoa pessoaRepository) {
        this.repository = repository;
        this.pacienteRepository = pacienteRepository;
        this.medicoRepository = medicoRepository;
        this.pessoaRepository = pessoaRepository;
    }

    @GetMapping("form")
    public ModelAndView form(RedirectAttributes redirectAttributes) {
        redirectAttributes.addFlashAttribute("mensagemErro",
                "Uma consulta somente pode ser registrada após a confirmação de presença em um agendamento.");
        return new ModelAndView("redirect:/agendamento/list");
    }

    @GetMapping("/list")
    public ModelAndView list(@RequestParam(required = false) Long medicoId,
                             @RequestParam(required = false) String nomePaciente,
                             @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate data,
                             ModelMap model,
                             Authentication authentication) {
        Medico medicoLogado = obterMedicoLogadoSeApenasMedico(authentication);
        Long filtroMedicoId = (medicoLogado != null) ? medicoLogado.getId() : medicoId;

        model.addAttribute("consultas", repository.buscar(filtroMedicoId, null, nomePaciente, data));
        model.addAttribute("medicos", medicoLogado != null ? java.util.List.of(medicoLogado) : medicoRepository.medicos());
        model.addAttribute("medicoLogado", medicoLogado);
        model.addAttribute("medicoId", filtroMedicoId);
        model.addAttribute("nomePaciente", nomePaciente);
        model.addAttribute("data", data);
        return new ModelAndView("consulta/list", model);
    }

    @PostMapping("save")
    public ModelAndView save(RedirectAttributes redirectAttributes) {
        redirectAttributes.addFlashAttribute("mensagemErro",
                "Uma consulta somente pode ser registrada após a confirmação de presença em um agendamento.");
        return new ModelAndView("redirect:/agendamento/list");
    }

    @GetMapping("/edit/{id}")
    public ModelAndView edit(@PathVariable("id") Long id,
                             ModelMap model,
                             Authentication authentication,
                             RedirectAttributes redirectAttributes) {
        Consulta consulta = repository.consulta(id);
        if (consulta == null) {
            redirectAttributes.addFlashAttribute("mensagemErro", "Consulta não encontrada.");
            return new ModelAndView("redirect:/consulta/list");
        }
        Medico medicoLogado = obterMedicoLogadoSeApenasMedico(authentication);
        if (medicoLogado != null && (consulta.getMedico() == null || !consulta.getMedico().getId().equals(medicoLogado.getId()))) {
            redirectAttributes.addFlashAttribute("mensagemErro", "Você só pode editar consultas atribuídas a você.");
            return new ModelAndView("redirect:/consulta/list");
        }
        model.addAttribute("consulta", consulta);
        model.addAttribute("pacientes", pacienteRepository.pacientes());
        model.addAttribute("medicos", medicoRepository.medicos());
        return new ModelAndView("consulta/form", model);
    }

    @Transactional
    @PostMapping("update")
    public ModelAndView update(@Validated({Default.class, Edicao.class}) Consulta consulta,
                               BindingResult result,
                               ModelMap model,
                               Authentication authentication,
                               RedirectAttributes redirectAttributes) {
        Medico medicoLogado = obterMedicoLogadoSeApenasMedico(authentication);
        Consulta existente = (consulta.getId() != null) ? repository.consulta(consulta.getId()) : null;
        if (existente == null) {
            redirectAttributes.addFlashAttribute("mensagemErro", "Consulta não encontrada.");
            return new ModelAndView("redirect:/consulta/list");
        }
        if (medicoLogado != null && (existente.getMedico() == null || !existente.getMedico().getId().equals(medicoLogado.getId()))) {
            redirectAttributes.addFlashAttribute("mensagemErro", "Você só pode alterar consultas atribuídas a você.");
            return new ModelAndView("redirect:/consulta/list");
        }

        if (result.hasErrors()) {
            model.addAttribute("pacientes", pacienteRepository.pacientes());
            model.addAttribute("medicos", medicoRepository.medicos());
            return new ModelAndView("consulta/form", model);
        }
        repository.update(consulta);
        redirectAttributes.addFlashAttribute("mensagemSucesso", "Consulta atualizada com sucesso.");
        return new ModelAndView(redirectAfterOperation(authentication, "/consulta/list"));
    }

    @Transactional
    @GetMapping("/remove/{id}")
    public ModelAndView remove(@PathVariable("id") Long id,
                               Authentication authentication,
                               RedirectAttributes redirectAttributes) {
        repository.remove(id);
        redirectAttributes.addFlashAttribute("mensagemSucesso", "Consulta removida com sucesso.");
        return new ModelAndView(redirectAfterOperation(authentication, "/consulta/list"));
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
