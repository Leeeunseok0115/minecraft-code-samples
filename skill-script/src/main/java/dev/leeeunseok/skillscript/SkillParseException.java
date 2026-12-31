package dev.leeeunseok.skillscript;

/** 읽을 수 없는 스킬 줄. 메시지는 서버 관리자에게 그대로 보여 준다. */
public final class SkillParseException extends Exception {

    public SkillParseException(String message) {
        super(message);
    }
}
