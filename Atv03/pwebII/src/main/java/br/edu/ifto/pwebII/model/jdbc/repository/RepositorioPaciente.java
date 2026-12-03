package br.edu.ifto.pwebII.model.jdbc.repository;

import br.edu.ifto.pwebII.model.entity.Paciente;
import jakarta.persistence.EntityManager;
import jakarta.persistence.LockModeType;
import jakarta.persistence.PersistenceContext;
import jakarta.persistence.Query;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public class RepositorioPaciente {

    @PersistenceContext
    private EntityManager editm;

    public void save(Paciente paciente){
        editm.persist(paciente);
    }

    public Paciente paciente(Long id){
        return editm.find(Paciente.class, id);

    }

    public List<Paciente> pacientes(){
        Query query = editm.createQuery("from Paciente p order by p.nome asc");
        return query.getResultList();
    }

    public List<Paciente> buscar(String termo) {
        if (termo == null || termo.isBlank()) {
            return pacientes();
        }
        Query query = editm.createQuery(
                "select p from Paciente p where " +
                "lower(p.nome) like lower(concat('%', :termo, '%')) or " +
                "lower(p.cpf) like lower(concat('%', :termo, '%')) or " +
                "lower(p.email) like lower(concat('%', :termo, '%')) " +
                "order by p.nome asc");
        query.setParameter("termo", termo.trim());
        return query.getResultList();
    }

    public List<Paciente> pacientesPorMedico(Long medicoId) {
        Query query = editm.createQuery("select distinct c.paciente from Consulta c where c.medico.id = :medicoId order by c.paciente.nome asc");
        query.setParameter("medicoId", medicoId);
        return query.getResultList();
    }

    public List<Paciente> buscarPorMedico(Long medicoId, String termo) {
        if (termo == null || termo.isBlank()) {
            return pacientesPorMedico(medicoId);
        }
        Query query = editm.createQuery(
                "select distinct c.paciente from Consulta c where c.medico.id = :medicoId and (" +
                "lower(c.paciente.nome) like lower(concat('%', :termo, '%')) or " +
                "lower(c.paciente.cpf) like lower(concat('%', :termo, '%')) or " +
                "lower(c.paciente.email) like lower(concat('%', :termo, '%'))" +
                ") order by c.paciente.nome asc");
        query.setParameter("medicoId", medicoId);
        query.setParameter("termo", termo.trim());
        return query.getResultList();
    }

    public void remove(Long id){
        Paciente p = editm.find(Paciente.class, id);
        if (p != null) {
            editm.createQuery("delete from Consulta c where c.paciente.id = :id").setParameter("id", id).executeUpdate();
            editm.createQuery(
                    "update Agenda a set a.status = br.edu.ifto.pwebII.model.entity.StatusAgenda.DISPONIVEL " +
                    "where a.id in (select ag.agenda.id from Agendamento ag where ag.paciente.id = :id and ag.status = br.edu.ifto.pwebII.model.entity.StatusAgendamento.AGENDADO)")
                    .setParameter("id", id).executeUpdate();
            editm.createQuery("delete from Agendamento ag where ag.paciente.id = :id").setParameter("id", id).executeUpdate();
            editm.remove(p);
        }
    }

    /**
     * Atualiza os dados do paciente.
     *
     * <p>A atualizacao e feita sobre a entidade gerenciada, e nao com
     * {@code merge} do objeto detached. O {@code merge} copia a lista de
     * consultas (vazia, pois o formulario nao a envia) para a entidade
     * gerenciada e, como a collection possui {@code orphanRemoval}, o
     * Hibernate remove as consultas do paciente como orfas.</p>
     *
     * @param paciente dados do paciente a atualizar
     */
    public void update(Paciente paciente){
        Paciente managed = editm.find(Paciente.class, paciente.getId());

        if (managed == null) {
            return;
        }

        managed.setNome(paciente.getNome());
        managed.setCpf(paciente.getCpf());
        managed.setEmail(paciente.getEmail());
        managed.setTelefone(paciente.getTelefone());

        if (paciente.getUsuario() != null) {
            if (managed.getUsuario() == null) {
                managed.setUsuario(new br.edu.ifto.pwebII.model.entity.Usuario());
            }
            if (paciente.getUsuario().getUsuario() != null && !paciente.getUsuario().getUsuario().isBlank()) {
                managed.getUsuario().setUsuario(paciente.getUsuario().getUsuario());
            }
            if (paciente.getUsuario().getSenha() != null && !paciente.getUsuario().getSenha().isBlank()) {
                managed.getUsuario().setSenha(paciente.getUsuario().getSenha());
            }
        }
    }









}

