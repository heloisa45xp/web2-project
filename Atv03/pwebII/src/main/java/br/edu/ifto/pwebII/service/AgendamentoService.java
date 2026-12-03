package br.edu.ifto.pwebII.service;

import br.edu.ifto.pwebII.model.entity.*;
import br.edu.ifto.pwebII.model.jdbc.repository.RepositorioConsulta;
import br.edu.ifto.pwebII.model.jdbc.repository.RepositorioPaciente;
import br.edu.ifto.pwebII.model.repository.AgendaRepository;
import br.edu.ifto.pwebII.model.repository.AgendamentoRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.List;

@Service
public class AgendamentoService {

    private final AgendamentoRepository agendamentoRepository;
    private final AgendaRepository agendaRepository;
    private final RepositorioPaciente pacienteRepository;
    private final RepositorioConsulta consultaRepository;

    public AgendamentoService(AgendamentoRepository agendamentoRepository,
                              AgendaRepository agendaRepository,
                              RepositorioPaciente pacienteRepository,
                              RepositorioConsulta consultaRepository) {
        this.agendamentoRepository = agendamentoRepository;
        this.agendaRepository = agendaRepository;
        this.pacienteRepository = pacienteRepository;
        this.consultaRepository = consultaRepository;
    }

    @Transactional
    public Agendamento realizarAgendamento(Long agendaId, Long pacienteId, String observacao) {
        if (agendaId == null) {
            throw new NegocioException("Selecione um horário disponível na agenda.");
        }
        if (pacienteId == null) {
            throw new NegocioException("Selecione o paciente para o agendamento.");
        }

        Agenda agenda = agendaRepository.findByIdForUpdate(agendaId)
                .orElseThrow(() -> new NegocioException("Horário da agenda não encontrado."));

        if (agenda.getStatus() != StatusAgenda.DISPONIVEL ||
                agendamentoRepository.existsByAgendaIdAndStatusIn(
                        agendaId, List.of(StatusAgendamento.AGENDADO, StatusAgendamento.REALIZADO))) {
            throw new NegocioException("Este horário não está mais disponível para agendamento.");
        }

        Paciente paciente = pacienteRepository.paciente(pacienteId);
        if (paciente == null) {
            throw new NegocioException("Paciente não encontrado.");
        }

        String obsLimpa = (observacao != null && !observacao.isBlank()) ? observacao.trim() : null;
        if (obsLimpa != null && obsLimpa.length() > 500) {
            throw new NegocioException("A observação deve ter no máximo 500 caracteres.");
        }

        Agendamento agendamento = new Agendamento(agenda, paciente, obsLimpa);
        agendamento.setStatus(StatusAgendamento.AGENDADO);

        agenda.setStatus(StatusAgenda.AGENDADO);
        agendaRepository.save(agenda);

        return agendamentoRepository.save(agendamento);
    }

    @Transactional
    public Consulta confirmarPresenca(Long agendamentoId, Double valor, String observacao) {
        Agendamento agendamento = agendamentoRepository.findById(agendamentoId)
                .orElseThrow(() -> new NegocioException("Agendamento não encontrado."));

        if (agendamento.getStatus() != StatusAgendamento.AGENDADO) {
            throw new NegocioException("Somente agendamentos com situação AGENDADO podem ter a presença confirmada.");
        }

        if (agendamento.getConsulta() != null) {
            throw new NegocioException("Este agendamento já possui uma consulta registrada.");
        }

        double valorConsulta = (valor != null) ? valor : 0.0;
        if (valorConsulta < 0) {
            throw new NegocioException("O valor da consulta não pode ser negativo.");
        }

        String obsFinal = (observacao != null && !observacao.isBlank())
                ? observacao.trim()
                : agendamento.getObservacao();
        if (obsFinal != null && obsFinal.length() > 500) {
            throw new NegocioException("A observação deve ter no máximo 500 caracteres.");
        }

        agendamento.setStatus(StatusAgendamento.REALIZADO);

        Consulta consulta = new Consulta();
        consulta.setData(agendamento.getAgenda().getDataHora());
        consulta.setValor(valorConsulta);
        consulta.setObservacao(obsFinal);
        consulta.setPaciente(agendamento.getPaciente());
        consulta.setMedico(agendamento.getAgenda().getMedico());
        consulta.setAgendamento(agendamento);

        consultaRepository.save(consulta);
        agendamento.setConsulta(consulta);
        agendamentoRepository.save(agendamento);

        return consulta;
    }

    @Transactional
    public void cancelarAgendamento(Long agendamentoId, Long pacienteAutenticadoId) {
        Agendamento agendamento = agendamentoRepository.findById(agendamentoId)
                .orElseThrow(() -> new NegocioException("Agendamento não encontrado."));

        if (pacienteAutenticadoId != null && !agendamento.getPaciente().getId().equals(pacienteAutenticadoId)) {
            throw new NegocioException("Você não tem permissão para cancelar o agendamento de outro paciente.");
        }

        if (agendamento.getStatus() == StatusAgendamento.REALIZADO) {
            throw new NegocioException("Não é possível cancelar um agendamento cuja consulta já foi realizada.");
        }
        if (agendamento.getStatus() == StatusAgendamento.CANCELADO) {
            throw new NegocioException("Este agendamento já está cancelado.");
        }

        Agenda agenda = agendaRepository.findByIdForUpdate(agendamento.getAgenda().getId())
                .orElseThrow(() -> new NegocioException("Horário da agenda não encontrado."));

        agendamento.setStatus(StatusAgendamento.CANCELADO);
        agenda.setStatus(StatusAgenda.DISPONIVEL);

        agendaRepository.save(agenda);
        agendamentoRepository.save(agendamento);
    }

    @Transactional(readOnly = true)
    public List<Agendamento> listarComFiltros(Long medicoId, Long pacienteId, String nomePaciente,
                                              LocalDate data, StatusAgendamento status) {
        String filtroNome = (nomePaciente != null && !nomePaciente.isBlank()) ? nomePaciente.trim() : null;
        return agendamentoRepository.buscarComFiltros(medicoId, pacienteId, filtroNome, data, status);
    }

    @Transactional(readOnly = true)
    public Agendamento buscarPorId(Long id) {
        return agendamentoRepository.findById(id).orElse(null);
    }
}
