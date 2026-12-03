package br.edu.ifto.pwebII.model.repository;

import br.edu.ifto.pwebII.model.entity.Agendamento;
import br.edu.ifto.pwebII.model.entity.StatusAgendamento;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;

public interface AgendamentoRepository extends JpaRepository<Agendamento, Long> {

    boolean existsByAgendaIdAndStatusIn(Long agendaId, Collection<StatusAgendamento> statuses);

    boolean existsByAgendaId(Long agendaId);

    @Query("""
            select ag from Agendamento ag
            join fetch ag.agenda a
            join fetch a.medico m
            join fetch ag.paciente p
            left join fetch ag.consulta c
            where (:medicoId is null or m.id = :medicoId)
              and (:pacienteId is null or p.id = :pacienteId)
              and (:nomePaciente is null or lower(p.nome) like lower(concat('%', :nomePaciente, '%')))
              and (:data is null or a.data = :data)
              and (:status is null or ag.status = :status)
            order by a.data desc, a.horario desc, ag.id desc
            """)
    List<Agendamento> buscarComFiltros(@Param("medicoId") Long medicoId,
                                       @Param("pacienteId") Long pacienteId,
                                       @Param("nomePaciente") String nomePaciente,
                                       @Param("data") LocalDate data,
                                       @Param("status") StatusAgendamento status);
}
