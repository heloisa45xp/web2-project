package br.edu.ifto.pwebII.service;

import br.edu.ifto.pwebII.model.entity.Agenda;
import br.edu.ifto.pwebII.model.entity.Medico;
import br.edu.ifto.pwebII.model.entity.StatusAgenda;
import br.edu.ifto.pwebII.model.jdbc.repository.RepositorioMedico;
import br.edu.ifto.pwebII.model.repository.AgendaRepository;
import br.edu.ifto.pwebII.model.repository.AgendamentoRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;

@Service
public class AgendaService {

    private final AgendaRepository agendaRepository;
    private final AgendamentoRepository agendamentoRepository;
    private final RepositorioMedico medicoRepository;

    public AgendaService(AgendaRepository agendaRepository,
                         AgendamentoRepository agendamentoRepository,
                         RepositorioMedico medicoRepository) {
        this.agendaRepository = agendaRepository;
        this.agendamentoRepository = agendamentoRepository;
        this.medicoRepository = medicoRepository;
    }

    @Transactional
    public Agenda cadastrarDisponibilidade(Long medicoId, LocalDate data, LocalTime horario) {
        if (medicoId == null) {
            throw new NegocioException("Selecione o médico.");
        }
        if (data == null || horario == null) {
            throw new NegocioException("Informe a data e o horário da disponibilidade.");
        }

        Medico medico = medicoRepository.medico(medicoId);
        if (medico == null) {
            throw new NegocioException("Médico não encontrado.");
        }

        LocalDateTime dataHora = LocalDateTime.of(data, horario);
        if (dataHora.isBefore(LocalDateTime.now().withSecond(0).withNano(0))) {
            throw new NegocioException("Não é possível cadastrar disponibilidade para data ou horário passado.");
        }

        if (agendaRepository.existsByMedicoIdAndDataAndHorario(medicoId, data, horario)) {
            throw new NegocioException("Este médico já possui um horário cadastrado para esta data e horário.");
        }

        Agenda agenda = new Agenda(medico, data, horario);
        agenda.setStatus(StatusAgenda.DISPONIVEL);
        return agendaRepository.save(agenda);
    }

    @Transactional(readOnly = true)
    public List<Agenda> listarDisponiveis(Long medicoId, LocalDate data) {
        return agendaRepository.buscarDisponiveis(medicoId, data);
    }

    @Transactional(readOnly = true)
    public List<Agenda> listarComFiltros(Long medicoId, LocalDate data, StatusAgenda status) {
        return agendaRepository.buscarComFiltros(medicoId, data, status);
    }

    @Transactional(readOnly = true)
    public Agenda buscarPorId(Long id) {
        return agendaRepository.findById(id).orElse(null);
    }

    @Transactional
    public void removerDisponibilidade(Long agendaId, Long medicoAutenticadoId) {
        Agenda agenda = agendaRepository.findById(agendaId)
                .orElseThrow(() -> new NegocioException("Horário da agenda não encontrado."));

        if (medicoAutenticadoId != null && !agenda.getMedico().getId().equals(medicoAutenticadoId)) {
            throw new NegocioException("Você só pode remover horários da sua própria agenda.");
        }

        if (agenda.getStatus() != StatusAgenda.DISPONIVEL) {
            throw new NegocioException("Não é possível remover um horário que está reservado.");
        }

        if (agendamentoRepository.existsByAgendaId(agendaId)) {
            throw new NegocioException("Não é possível remover este horário pois ele possui histórico de agendamentos.");
        }

        agendaRepository.delete(agenda);
    }
}
