package br.edu.ifto.pwebII.model.repository;

import br.edu.ifto.pwebII.model.entity.Agenda;
import br.edu.ifto.pwebII.model.entity.StatusAgenda;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.Optional;

public interface AgendaRepository extends JpaRepository<Agenda, Long> {

    boolean existsByMedicoIdAndDataAndHorario(Long medicoId, LocalDate data, LocalTime horario);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select a from Agenda a where a.id = :id")
    Optional<Agenda> findByIdForUpdate(@Param("id") Long id);

    @Query("""
            select a from Agenda a
            join fetch a.medico m
            where a.status = br.edu.ifto.pwebII.model.entity.StatusAgenda.DISPONIVEL
              and (:medicoId is null or m.id = :medicoId)
              and (:data is null or a.data = :data)
            order by a.data asc, a.horario asc, m.nome asc
            """)
    List<Agenda> buscarDisponiveis(@Param("medicoId") Long medicoId,
                                   @Param("data") LocalDate data);

    @Query("""
            select a from Agenda a
            join fetch a.medico m
            where (:medicoId is null or m.id = :medicoId)
              and (:data is null or a.data = :data)
              and (:status is null or a.status = :status)
            order by a.data asc, a.horario asc, m.nome asc
            """)
    List<Agenda> buscarComFiltros(@Param("medicoId") Long medicoId,
                                  @Param("data") LocalDate data,
                                  @Param("status") StatusAgenda status);
}
