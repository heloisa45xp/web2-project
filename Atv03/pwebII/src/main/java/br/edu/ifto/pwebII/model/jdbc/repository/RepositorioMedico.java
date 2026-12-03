package br.edu.ifto.pwebII.model.jdbc.repository;

import br.edu.ifto.pwebII.model.entity.Medico;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import jakarta.persistence.Query;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public class RepositorioMedico {
    @PersistenceContext
    private EntityManager editm;

  public void save(Medico medico){
      editm.persist(medico);
  }

  public Medico medico(Long id) {
      return editm.find(Medico.class, id);
  }

  public List<Medico> medicos() {
      Query query = editm.createQuery("from Medico m order by m.nome asc");
      return query.getResultList();
  }

  public List<Medico> buscar(String termo) {
      if (termo == null || termo.isBlank()) {
          return medicos();
      }
      Query query = editm.createQuery(
              "select m from Medico m where " +
              "lower(m.nome) like lower(concat('%', :termo, '%')) or " +
              "lower(m.crm) like lower(concat('%', :termo, '%')) or " +
              "lower(m.cpf) like lower(concat('%', :termo, '%')) or " +
              "lower(m.email) like lower(concat('%', :termo, '%')) " +
              "order by m.nome asc");
      query.setParameter("termo", termo.trim());
      return query.getResultList();
  }

  public void remove(Long id) {
      Medico m = editm.find(Medico.class, id);
      if (m != null) {
          editm.createQuery("delete from Consulta c where c.medico.id = :id").setParameter("id", id).executeUpdate();
          editm.createQuery("delete from Agendamento ag where ag.agenda.id in (select a.id from Agenda a where a.medico.id = :id)").setParameter("id", id).executeUpdate();
          editm.createQuery("delete from Agenda a where a.medico.id = :id").setParameter("id", id).executeUpdate();
          editm.remove(m);
      }
  }

  /**
   * Atualiza os dados do medico.
   *
   * <p>A atualizacao e feita sobre a entidade gerenciada, e nao com
   * {@code merge} do objeto detached. O {@code merge} copia a lista de
   * consultas (vazia, pois o formulario nao a envia) para a entidade
   * gerenciada e, como a collection possui {@code orphanRemoval}, o
   * Hibernate remove as consultas do medico como orfas.</p>
   *
   * @param medico dados do medico a atualizar
   */
  public void update(Medico medico) {
      Medico managed = editm.find(Medico.class, medico.getId());

      if (managed == null) {
          return;
      }

      managed.setNome(medico.getNome());
      managed.setCpf(medico.getCpf());
      managed.setEmail(medico.getEmail());
      managed.setTelefone(medico.getTelefone());
      managed.setCrm(medico.getCrm());

      if (medico.getUsuario() != null) {
          if (managed.getUsuario() == null) {
              managed.setUsuario(new br.edu.ifto.pwebII.model.entity.Usuario());
          }
          if (medico.getUsuario().getUsuario() != null && !medico.getUsuario().getUsuario().isBlank()) {
              managed.getUsuario().setUsuario(medico.getUsuario().getUsuario());
          }
          if (medico.getUsuario().getSenha() != null && !medico.getUsuario().getSenha().isBlank()) {
              managed.getUsuario().setSenha(medico.getUsuario().getSenha());
          }
      }
  }

  /**
   * Verifica se ja existe um medico cadastrado com o CRM informado.
   *
   * @param crm         CRM procurado
   * @param idIgnorado  identificador a desconsiderar na busca (usado na edicao
   *                    para nao encontrar o proprio registro)
   * @return true quando existe outro medico com o mesmo CRM
   */
  public boolean existeCrm(String crm, Long idIgnorado) {
      String jpql = "select count(m) from Medico m where m.crm = :crm";

      if (idIgnorado != null) {
          jpql += " and m.id <> :id";
      }

      Query query = editm.createQuery(jpql);
      query.setParameter("crm", crm);

      if (idIgnorado != null) {
          query.setParameter("id", idIgnorado);
      }

      return ((Number) query.getSingleResult()).longValue() > 0;
  }

}

