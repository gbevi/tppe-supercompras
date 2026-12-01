package supercompras;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Dublê de {@link PedidoRepositorio} em memória, compartilhado pelos testes do grupo.
 *
 * <p>Guarda, na ordem das chamadas, todos os pedidos que o sistema tentou salvar e os que
 * foram salvos. A falha é injetável por comprador:
 * <pre>
 * RepositorioEmMemoria repo = new RepositorioEmMemoria().falhaAoSalvar("bia");
 * </pre>
 *
 * <p>Atenção: guarda a própria referência de cada {@link Pedido}, não uma cópia. Enquanto o
 * {@code Pedido} do legado for mutável, o que {@link #tentativas()} e {@link #salvos()} mostram
 * reflete o estado atual do objeto, inclusive alterações feitas depois do {@code salvar}. Para
 * conferir o valor gravado, leia os campos logo após a chamada. Com a RN-12 (issue #38) o
 * {@code Pedido} fica imutável e esta ressalva deixa de valer.
 */
final class RepositorioEmMemoria implements PedidoRepositorio {

    private final List<Pedido> tentativas = new ArrayList<>();
    private final List<Pedido> salvos = new ArrayList<>();
    private final Map<String, RuntimeException> falhasPorComprador = new HashMap<>();

    /** O {@code salvar} do pedido deste comprador lança {@link PersistenciaException}. */
    RepositorioEmMemoria falhaAoSalvar(String compradorId) {
        return falhaAoSalvar(compradorId,
                new PersistenciaException("falha injetada ao salvar o pedido de " + compradorId, null));
    }

    /** O {@code salvar} do pedido deste comprador lança a falha informada. */
    RepositorioEmMemoria falhaAoSalvar(String compradorId, RuntimeException falha) {
        falhasPorComprador.put(compradorId, falha);
        return this;
    }

    @Override
    public void salvar(Pedido pedido) {
        tentativas.add(pedido);
        String compradorId = pedido == null ? null : pedido.getCompradorId();
        RuntimeException falha = falhasPorComprador.get(compradorId);
        if (falha != null) {
            throw falha;
        }
        salvos.add(pedido);
    }

    @Override
    public List<Pedido> buscarPorComprador(String compradorId) {
        List<Pedido> doComprador = new ArrayList<>();
        for (Pedido pedido : salvos) {
            if (pedido != null && compradorId != null && compradorId.equals(pedido.getCompradorId())) {
                doComprador.add(pedido);
            }
        }
        return Collections.unmodifiableList(doComprador);
    }

    /** Todos os pedidos passados a {@code salvar}, na ordem, inclusive os que falharam. */
    List<Pedido> tentativas() {
        return Collections.unmodifiableList(new ArrayList<>(tentativas));
    }

    /** Pedidos salvos com sucesso, na ordem. */
    List<Pedido> salvos() {
        return Collections.unmodifiableList(new ArrayList<>(salvos));
    }
}
