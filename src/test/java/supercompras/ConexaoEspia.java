package supercompras;

import java.lang.reflect.InvocationHandler;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;

final class ConexaoEspia implements InvocationHandler {

    private final Connection real;
    private final Connection proxy;

    private int statementsAbertos;
    private int statementsFechados;
    private int resultSetsAbertos;
    private int resultSetsFechados;
    private int commits;
    private int rollbacks;
    private boolean conexaoFechada;
    private final List<Boolean> autoCommitDefinido = new ArrayList<>();
    private int executeUpdates;
    private int ordemDaFalhaInjetada;

    private ConexaoEspia(Connection real) {
        this.real = real;
        this.proxy = (Connection) Proxy.newProxyInstance(
                ConexaoEspia.class.getClassLoader(),
                new Class<?>[] { Connection.class },
                this);
    }

    static ConexaoEspia espiar(Connection real) {
        return new ConexaoEspia(real);
    }

    Connection conexao() {
        return proxy;
    }

    void falharNoExecuteUpdate(int ordem) {
        this.ordemDaFalhaInjetada = ordem;
    }

    int executeUpdates() {
        return executeUpdates;
    }

    int statementsAbertos() {
        return statementsAbertos;
    }

    int statementsFechados() {
        return statementsFechados;
    }

    int resultSetsAbertos() {
        return resultSetsAbertos;
    }

    int resultSetsFechados() {
        return resultSetsFechados;
    }

    int statementsVazados() {
        return statementsAbertos - statementsFechados;
    }

    int resultSetsVazados() {
        return resultSetsAbertos - resultSetsFechados;
    }

    int commits() {
        return commits;
    }

    int rollbacks() {
        return rollbacks;
    }

    boolean conexaoFechada() {
        return conexaoFechada;
    }

    List<Boolean> autoCommitDefinido() {
        return List.copyOf(autoCommitDefinido);
    }

    @Override
    public Object invoke(Object instancia, Method metodo, Object[] argumentos) throws Throwable {
        switch (metodo.getName()) {
            case "close" -> conexaoFechada = true;
            case "commit" -> commits++;
            case "rollback" -> rollbacks++;
            case "setAutoCommit" -> autoCommitDefinido.add((Boolean) argumentos[0]);
            default -> { }
        }
        Object resultado = invocar(real, metodo, argumentos);
        if (resultado instanceof Statement statement) {
            statementsAbertos++;
            return envolverStatement(statement, metodo.getReturnType());
        }
        return resultado;
    }

    private Object envolverStatement(Statement alvo, Class<?> tipoDeclarado) {
        return Proxy.newProxyInstance(
                ConexaoEspia.class.getClassLoader(),
                new Class<?>[] { tipoDeclarado },
                (instancia, metodo, argumentos) -> {
                    if ("close".equals(metodo.getName())) {
                        statementsFechados++;
                    }
                    if ("executeUpdate".equals(metodo.getName())) {
                        executeUpdates++;
                        if (executeUpdates == ordemDaFalhaInjetada) {
                            throw new SQLException("falha injetada pela espia", "08006");
                        }
                    }
                    Object resultado = invocar(alvo, metodo, argumentos);
                    if (resultado instanceof ResultSet resultSet) {
                        resultSetsAbertos++;
                        return envolverResultSet(resultSet);
                    }
                    return resultado;
                });
    }

    private Object envolverResultSet(ResultSet alvo) {
        return Proxy.newProxyInstance(
                ConexaoEspia.class.getClassLoader(),
                new Class<?>[] { ResultSet.class },
                (instancia, metodo, argumentos) -> {
                    if ("close".equals(metodo.getName())) {
                        resultSetsFechados++;
                    }
                    return invocar(alvo, metodo, argumentos);
                });
    }

    private static Object invocar(Object alvo, Method metodo, Object[] argumentos) throws Throwable {
        try {
            return metodo.invoke(alvo, argumentos);
        } catch (InvocationTargetException e) {
            throw e.getCause();
        }
    }
}
