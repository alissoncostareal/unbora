package com.unbora.api.domain.insight.check;

/** Uma parte do sistema que o painel acompanha. Para incluir outra, basta uma nova classe com @Component. */
public interface SystemCheck {

    /** OK funciona; DOWN devia funcionar e nao funciona; OFF ainda nao foi configurado. */
    enum State { OK, DOWN, OFF }

    record Result(State state, String detail) {
        public static Result ok(String detail) { return new Result(State.OK, detail); }
        public static Result down(String detail) { return new Result(State.DOWN, detail); }
        public static Result off(String detail) { return new Result(State.OFF, detail); }
    }

    String name();

    /** Uma excecao conta como DOWN. */
    Result check() throws Exception;
}
