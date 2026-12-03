package br.edu.ifto.pwebII.model.jdbc.repository;

import br.edu.ifto.pwebII.model.entity.Consulta;
import br.edu.ifto.pwebII.model.entity.Medico;
import br.edu.ifto.pwebII.model.entity.Paciente;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import jakarta.persistence.Query;
import jakarta.persistence.TypedQuery;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;


@Repository
public class RepositorioConsulta {

    @PersistenceContext
    private EntityManager editm;

    public void save(Consulta consulta) {
        editm.persist(consulta);
    }

    public Consulta consulta(Long id) {
        return editm.find(Consulta.class, id);
    }

    public List<Consulta> consultas() {
        Query query = editm.createQuery("from Consulta c order by c.data desc");
        return query.getResultList();
    }

    public List<Consulta> buscar(Long medicoId, Long pacienteId, String nomePaciente, LocalDate data) {
        StringBuilder jpql = new StringBuilder(
                "select distinct c from Consulta c " +
                "join fetch c.paciente p " +
                "join fetch c.medico m " +
                "left join fetch c.agendamento ag " +
                "where 1=1 ");

        if (medicoId != null) {
            jpql.append("and m.id = :medicoId ");
        }
        if (pacienteId != null) {
            jpql.append("and p.id = :pacienteId ");
        }
        if (nomePaciente != null && !nomePaciente.isBlank()) {
            jpql.append("and lower(p.nome) like lower(concat('%', :nomePaciente, '%')) ");
        }
        if (data != null) {
            jpql.append("and c.data >= :inicio and c.data <= :fim ");
        }
        jpql.append("order by c.data desc");

        TypedQuery<Consulta> query = editm.createQuery(jpql.toString(), Consulta.class);
        if (medicoId != null) {
            query.setParameter("medicoId", medicoId);
        }
        if (pacienteId != null) {
            query.setParameter("pacienteId", pacienteId);
        }
        if (nomePaciente != null && !nomePaciente.isBlank()) {
            query.setParameter("nomePaciente", nomePaciente.trim());
        }
        if (data != null) {
            query.setParameter("inicio", data.atStartOfDay());
            query.setParameter("fim", LocalDateTime.of(data, LocalTime.MAX));
        }
        return query.getResultList();
    }

    public List<Consulta> consultasPorPaciente(Long pacienteId) {
        Query query = editm.createQuery("select distinct c from Consulta c where c.paciente.id = :pacienteId order by c.data desc");
        query.setParameter("pacienteId", pacienteId);
        return query.getResultList();
    }

    public List<Consulta> consultasPorMedico(Long medicoId) {
        Query query = editm.createQuery("select distinct c from Consulta c where c.medico.id = :medicoId order by c.data desc");
        query.setParameter("medicoId", medicoId);
        return query.getResultList();
    }

    public void remove(Long id) {
        Consulta c = editm.find(Consulta.class, id);
        if (c != null) {
            if (c.getAgendamento() != null) {
                c.getAgendamento().setConsulta(null);
                c.setAgendamento(null);
            }
            editm.remove(c);
        }
    }

    public void update(Consulta consulta) {
        Consulta managed = editm.find(Consulta.class, consulta.getId());
        if (managed == null) {
            return;
        }
        managed.setData(consulta.getData());
        managed.setValor(consulta.getValor());
        managed.setObservacao(consulta.getObservacao());
        managed.setAnotacoes(consulta.getAnotacoes());
        if (consulta.getPaciente() != null && consulta.getPaciente().getId() != null) {
            Paciente p = editm.find(Paciente.class, consulta.getPaciente().getId());
            if (p != null) {
                managed.setPaciente(p);
            }
        }
        if (consulta.getMedico() != null && consulta.getMedico().getId() != null) {
            Medico m = editm.find(Medico.class, consulta.getMedico().getId());
            if (m != null) {
                managed.setMedico(m);
            }
        }
    }
}
