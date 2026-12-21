package com.beyt.jdq.core.model.exception;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ResponseStatus;

/**
 * A request parameter of the expression style ({@code where}, {@code select}, {@code sort}, {@code page},
 * {@code size}, {@code distinct}) can not be understood. Nothing is guessed: the request is rejected.
 * <p>
 * Spring MVC answers with 400 Bad Request unless the application handles the exception itself.
 */
@ResponseStatus(HttpStatus.BAD_REQUEST)
public class DynamicQueryExpressionException extends DynamicQueryIllegalArgumentException {

    private final String parameter;
    private final int position;

    /**
     * @param parameter name of the request parameter
     * @param position  index of the character the problem was found at (0 based), -1 when it is not about a position
     * @param problem   what is wrong
     */
    public DynamicQueryExpressionException(String parameter, int position, String problem) {
        super("Invalid '" + parameter + "' parameter" + (position >= 0 ? " at position " + position : "") + ": " + problem);
        this.parameter = parameter;
        this.position = position;
    }

    /**
     * @return name of the request parameter that can not be understood
     */
    public String getParameter() {
        return parameter;
    }

    /**
     * @return index of the character the problem was found at (0 based), -1 when it is not about a position
     */
    public int getPosition() {
        return position;
    }
}
