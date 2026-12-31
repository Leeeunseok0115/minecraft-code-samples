package dev.leeeunseok.skillscript;

/** 읽을 수 없는 계산식. 메시지는 서버 관리자에게 그대로 보여 준다. */
public final class FormulaException extends Exception {

    public FormulaException(String message) {
        super(message);
    }
}
