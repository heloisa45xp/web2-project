package br.edu.ifto.pwebII;

import br.edu.ifto.pwebII.model.entity.*;
import br.edu.ifto.pwebII.model.jdbc.repository.RepositorioConsulta;
import br.edu.ifto.pwebII.model.repository.AgendaRepository;
import br.edu.ifto.pwebII.model.repository.AgendamentoRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.MockMvcAutoConfiguration;
import org.springframework.context.annotation.Import;
import org.springframework.test.web.servlet.MockMvc;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@Import(MockMvcAutoConfiguration.class)
class AgendaAgendamentoTests {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private AgendaRepository agendaRepository;

    @Autowired
    private AgendamentoRepository agendamentoRepository;

    @Autowired
    private RepositorioConsulta consultaRepository;

    @Test
    @DisplayName("Deve cadastrar disponibilidade na agenda e impedir horarios duplicados para o mesmo medico")
    void deveCadastrarDisponibilidadeEImpedirDuplicado() throws Exception {
        LocalDate dataFutura = LocalDate.of(2027, 5, 20);
        LocalTime horario = LocalTime.of(8, 30);

        // Secretario cadastra disponibilidade para Dr. Roberto (id=3)
        mockMvc.perform(post("/agenda/save")
                        .with(csrf())
                        .with(user("secretario").roles("SECRETARIO"))
                        .param("medicoId", "3")
                        .param("data", dataFutura.toString())
                        .param("horario", "08:30"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/agenda/list"));

        assertThat(agendaRepository.existsByMedicoIdAndDataAndHorario(3L, dataFutura, horario)).isTrue();
        List<Agenda> agendas = agendaRepository.buscarDisponiveis(3L, dataFutura);
        assertThat(agendas).hasSize(1);
        assertThat(agendas.get(0).getStatus()).isEqualTo(StatusAgenda.DISPONIVEL);

        // Tentativa duplicada para o mesmo medico, data e horario deve retornar formulario com erro
        long totalAntes = agendaRepository.count();
        mockMvc.perform(post("/agenda/save")
                        .with(csrf())
                        .with(user("secretario").roles("SECRETARIO"))
                        .param("medicoId", "3")
                        .param("data", dataFutura.toString())
                        .param("horario", "08:30"))
                .andExpect(status().isOk())
                .andExpect(model().attributeExists("mensagemErro"));

        assertThat(agendaRepository.count()).isEqualTo(totalAntes);
    }

    @Test
    @DisplayName("Medico so pode cadastrar disponibilidade para si mesmo")
    void medicoCadastraDisponibilidadeApenasParaSi() throws Exception {
        LocalDate dataFutura = LocalDate.of(2027, 6, 10);
        LocalTime horario = LocalTime.of(11, 0);

        // dr.roberto (id=3) tenta enviar medicoId=4 (Dra. Maria), mas sistema força para id=3
        mockMvc.perform(post("/agenda/save")
                        .with(csrf())
                        .with(user("dr.roberto").roles("MEDICO"))
                        .param("medicoId", "4")
                        .param("data", dataFutura.toString())
                        .param("horario", "11:00"))
                .andExpect(status().is3xxRedirection());

        assertThat(agendaRepository.existsByMedicoIdAndDataAndHorario(3L, dataFutura, horario)).isTrue();
        assertThat(agendaRepository.existsByMedicoIdAndDataAndHorario(4L, dataFutura, horario)).isFalse();
    }

    @Test
    @DisplayName("Paciente visualiza apenas horarios disponiveis, realiza agendamento sem criar consulta e impede reserva duplicada")
    void fluxoAgendamentoEImpedimentoReservaDuplicada() throws Exception {
        // Cria horario exclusivo para este teste
        LocalDate dataTeste = LocalDate.of(2027, 7, 15);
        mockMvc.perform(post("/agenda/save")
                        .with(csrf())
                        .with(user("admin").roles("ADMIN"))
                        .param("medicoId", "4")
                        .param("data", dataTeste.toString())
                        .param("horario", "09:00"))
                .andExpect(status().is3xxRedirection());

        Agenda agenda = agendaRepository.buscarDisponiveis(4L, dataTeste).get(0);
        int consultasAntes = consultaRepository.consultas().size();

        // Pagina de disponiveis exibe apenas DISPONIVEL
        mockMvc.perform(get("/agenda/disponiveis")
                        .with(user("heloisa").roles("PACIENTE"))
                        .param("medicoId", "4")
                        .param("data", dataTeste.toString()))
                .andExpect(status().isOk())
                .andExpect(model().attributeExists("agendas"));

        // Heloisa (id=1) realiza agendamento (mesmo se tentar passar pacienteId=2, vincula a ela mesma)
        mockMvc.perform(post("/agendamento/agendar")
                        .with(csrf())
                        .with(user("heloisa").roles("PACIENTE"))
                        .param("agendaId", agenda.getId().toString())
                        .param("pacienteId", "2")
                        .param("observacao", "Dor de cabeça frequente"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/agendamento/meus-agendamentos"));

        Agenda agendaAtualizada = agendaRepository.findById(agenda.getId()).orElseThrow();
        assertThat(agendaAtualizada.getStatus()).isEqualTo(StatusAgenda.AGENDADO);

        // Nenhuma consulta deve ter sido criada apenas com o agendamento!
        assertThat(consultaRepository.consultas()).hasSize(consultasAntes);

        List<Agendamento> agendamentos = agendamentoRepository.buscarComFiltros(4L, 1L, null, dataTeste, StatusAgendamento.AGENDADO);
        assertThat(agendamentos).hasSize(1);
        assertThat(agendamentos.get(0).getPaciente().getId()).isEqualTo(1L);

        // Outro paciente (Tandson) tenta agendar o mesmo horario ja reservado -> bloqueado!
        long qtdAgendamentosAntes = agendamentoRepository.count();
        mockMvc.perform(post("/agendamento/agendar")
                        .with(csrf())
                        .with(user("tandson").roles("PACIENTE"))
                        .param("agendaId", agenda.getId().toString())
                        .param("observacao", "Tentativa duplicada"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/agenda/disponiveis"))
                .andExpect(flash().attributeExists("mensagemErro"));

        assertThat(agendamentoRepository.count()).isEqualTo(qtdAgendamentosAntes);
    }

    @Test
    @DisplayName("Somente clinica confirma presenca e registra Consulta vinculada ao Agendamento")
    void confirmarPresencaERegistrarConsulta() throws Exception {
        LocalDate dataTeste = LocalDate.of(2027, 8, 20);
        mockMvc.perform(post("/agenda/save")
                        .with(csrf())
                        .with(user("secretario").roles("SECRETARIO"))
                        .param("medicoId", "3")
                        .param("data", dataTeste.toString())
                        .param("horario", "14:00"))
                .andExpect(status().is3xxRedirection());

        Agenda agenda = agendaRepository.buscarDisponiveis(3L, dataTeste).get(0);

        mockMvc.perform(post("/agendamento/agendar")
                        .with(csrf())
                        .with(user("secretario").roles("SECRETARIO"))
                        .param("agendaId", agenda.getId().toString())
                        .param("pacienteId", "2")
                        .param("observacao", "Check-up anual"))
                .andExpect(status().is3xxRedirection());

        Agendamento agendamento = agendamentoRepository
                .buscarComFiltros(3L, 2L, null, dataTeste, StatusAgendamento.AGENDADO)
                .get(0);

        // Paciente e Medico NAO podem confirmar presenca
        mockMvc.perform(post("/agendamento/confirmar/" + agendamento.getId())
                        .with(csrf())
                        .with(user("tandson").roles("PACIENTE"))
                        .param("valor", "200.00"))
                .andExpect(status().isForbidden());

        mockMvc.perform(post("/agendamento/confirmar/" + agendamento.getId())
                        .with(csrf())
                        .with(user("dr.roberto").roles("MEDICO"))
                        .param("valor", "200.00"))
                .andExpect(status().isForbidden());

        int consultasAntes = consultaRepository.consultas().size();

        // Secretario confirma presenca
        mockMvc.perform(post("/agendamento/confirmar/" + agendamento.getId())
                        .with(csrf())
                        .with(user("secretario").roles("SECRETARIO"))
                        .param("valor", "350.00")
                        .param("observacao", "Paciente compareceu no horario"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/agendamento/list"))
                .andExpect(flash().attributeExists("mensagemSucesso"));

        Agendamento agendamentoAtualizado = agendamentoRepository.findById(agendamento.getId()).orElseThrow();
        assertThat(agendamentoAtualizado.getStatus()).isEqualTo(StatusAgendamento.REALIZADO);

        List<Consulta> todasConsultas = consultaRepository.consultas();
        assertThat(todasConsultas).hasSize(consultasAntes + 1);

        Consulta consultaRegistrada = todasConsultas.stream()
                .filter(c -> c.getAgendamento() != null && c.getAgendamento().getId().equals(agendamento.getId()))
                .findFirst()
                .orElseThrow();
        assertThat(consultaRegistrada.getPaciente().getId()).isEqualTo(2L);
        assertThat(consultaRegistrada.getMedico().getId()).isEqualTo(3L);
        assertThat(consultaRegistrada.getValor()).isEqualTo(350.00);
        assertThat(consultaRegistrada.getData()).isEqualTo(dataTeste.atTime(14, 0));
    }

    @Test
    @DisplayName("Cancelar agendamento libera horario na agenda para novo agendamento e impede cancelamento por outro paciente")
    void cancelarAgendamentoLiberaHorarioParaNovoPaciente() throws Exception {
        LocalDate dataTeste = LocalDate.of(2027, 9, 5);
        mockMvc.perform(post("/agenda/save")
                        .with(csrf())
                        .with(user("admin").roles("ADMIN"))
                        .param("medicoId", "3")
                        .param("data", dataTeste.toString())
                        .param("horario", "16:00"))
                .andExpect(status().is3xxRedirection());

        Agenda agenda = agendaRepository.buscarDisponiveis(3L, dataTeste).get(0);

        // Heloisa (id=1) agenda
        mockMvc.perform(post("/agendamento/agendar")
                        .with(csrf())
                        .with(user("heloisa").roles("PACIENTE"))
                        .param("agendaId", agenda.getId().toString()))
                .andExpect(status().is3xxRedirection());

        Agendamento agendamentoHeloisa = agendamentoRepository
                .buscarComFiltros(3L, 1L, null, dataTeste, StatusAgendamento.AGENDADO)
                .get(0);

        // Tandson tenta cancelar o agendamento de Heloisa -> erro de permissao
        mockMvc.perform(post("/agendamento/cancelar/" + agendamentoHeloisa.getId())
                        .with(csrf())
                        .with(user("tandson").roles("PACIENTE")))
                .andExpect(status().is3xxRedirection())
                .andExpect(flash().attributeExists("mensagemErro"));

        assertThat(agendamentoRepository.findById(agendamentoHeloisa.getId()).orElseThrow().getStatus())
                .isEqualTo(StatusAgendamento.AGENDADO);

        // Heloisa cancela seu proprio agendamento
        mockMvc.perform(post("/agendamento/cancelar/" + agendamentoHeloisa.getId())
                        .with(csrf())
                        .with(user("heloisa").roles("PACIENTE")))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/agendamento/meus-agendamentos"))
                .andExpect(flash().attributeExists("mensagemSucesso"));

        assertThat(agendamentoRepository.findById(agendamentoHeloisa.getId()).orElseThrow().getStatus())
                .isEqualTo(StatusAgendamento.CANCELADO);
        assertThat(agendaRepository.findById(agenda.getId()).orElseThrow().getStatus())
                .isEqualTo(StatusAgenda.DISPONIVEL);

        // Tandson agora consegue agendar exatamente o mesmo horario liberado!
        mockMvc.perform(post("/agendamento/agendar")
                        .with(csrf())
                        .with(user("tandson").roles("PACIENTE"))
                        .param("agendaId", agenda.getId().toString())
                        .param("observacao", "Novo agendamento apos cancelamento"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/agendamento/meus-agendamentos"));

        assertThat(agendaRepository.findById(agenda.getId()).orElseThrow().getStatus())
                .isEqualTo(StatusAgenda.AGENDADO);
        List<Agendamento> agendamentoTandson = agendamentoRepository
                .buscarComFiltros(3L, 2L, null, dataTeste, StatusAgendamento.AGENDADO);
        assertThat(agendamentoTandson).hasSize(1);
    }

    @Test
    @DisplayName("Controle de acesso e filtros nas listagens de agenda, agendamentos, pacientes, medicos e consultas")
    void controleAcessoEFiltros() throws Exception {
        mockMvc.perform(get("/agenda/list").with(user("heloisa").roles("PACIENTE")))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/agenda/form").with(user("heloisa").roles("PACIENTE")))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/agendamento/list").with(user("heloisa").roles("PACIENTE")))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/agenda/disponiveis").with(user("heloisa").roles("PACIENTE")))
                .andExpect(status().isOk());

        mockMvc.perform(get("/agendamento/meus-agendamentos").with(user("heloisa").roles("PACIENTE")))
                .andExpect(status().isOk());

        mockMvc.perform(get("/agenda/list").with(user("dr.roberto").roles("MEDICO")).param("status", "DISPONIVEL"))
                .andExpect(status().isOk());

        mockMvc.perform(get("/agendamento/list").with(user("secretario").roles("SECRETARIO")).param("nomePaciente", "Heloisa"))
                .andExpect(status().isOk());

        mockMvc.perform(get("/paciente/list").with(user("secretario").roles("SECRETARIO")).param("busca", "Heloisa"))
                .andExpect(status().isOk());

        mockMvc.perform(get("/medico/list").with(user("admin").roles("ADMIN")).param("busca", "Roberto"))
                .andExpect(status().isOk());

        mockMvc.perform(get("/consulta/list").with(user("secretario").roles("SECRETARIO")).param("nomePaciente", "Heloisa"))
                .andExpect(status().isOk());

        // Medico pode acessar sua propria agenda de consultas
        mockMvc.perform(get("/medico/minha-agenda").with(user("dr.roberto").roles("MEDICO")))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/medico/consultas/3"));

        mockMvc.perform(get("/medico/consultas/3").with(user("dr.roberto").roles("MEDICO")))
                .andExpect(status().isOk());

        // Medico nao pode ver consultas de outro medico (id=4): redireciona para id=3
        mockMvc.perform(get("/medico/consultas/4").with(user("dr.roberto").roles("MEDICO")))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/medico/consultas/3"));
    }

    @Test
    @DisplayName("Medico visualiza apenas sua propria disponibilidade em /agenda/disponiveis e /agenda/list")
    @SuppressWarnings("unchecked")
    void medicoVisualizaApenasSuaPropriaDisponibilidade() throws Exception {
        // import.sql possui horario disponivel para Dra. Maria (id=4) e para Dr. Roberto (id=3)
        // Mesmo tentando filtrar por medicoId=4, dr.roberto (id=3) so ve seus proprios horarios
        var resultDisponiveis = mockMvc.perform(get("/agenda/disponiveis")
                        .with(user("dr.roberto").roles("MEDICO"))
                        .param("medicoId", "4"))
                .andExpect(status().isOk())
                .andReturn();

        List<Agenda> agendasDisponiveis = (List<Agenda>) resultDisponiveis.getModelAndView().getModel().get("agendas");
        assertThat(agendasDisponiveis).isNotEmpty();
        assertThat(agendasDisponiveis).allMatch(a -> a.getMedico().getId().equals(3L));

        List<Medico> medicosNoModel = (List<Medico>) resultDisponiveis.getModelAndView().getModel().get("medicos");
        assertThat(medicosNoModel).hasSize(1);
        assertThat(medicosNoModel.get(0).getId()).isEqualTo(3L);

        var resultAgendaList = mockMvc.perform(get("/agenda/list")
                        .with(user("dr.roberto").roles("MEDICO"))
                        .param("medicoId", "4"))
                .andExpect(status().isOk())
                .andReturn();

        List<Agenda> agendasGerais = (List<Agenda>) resultAgendaList.getModelAndView().getModel().get("agendas");
        assertThat(agendasGerais).isNotEmpty();
        assertThat(agendasGerais).allMatch(a -> a.getMedico().getId().equals(3L));
    }
}
