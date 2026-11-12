package com.csit321g2.ler.assessiq.util;

import com.csit321g2.ler.assessiq.exception.BadRequestException;
import com.csit321g2.ler.assessiq.model.HasId;

public final class Refs {

    private Refs() {
    }

    /** Returns the id of a referenced entity, e.g. {"quiz": {"id": 1}}, or throws 400 if it is missing. */
    public static Long requireId(HasId ref, String name) {
        if (ref == null || ref.getId() == null) {
            throw new BadRequestException(name + ".id is required");
        }
        return ref.getId();
    }
}
