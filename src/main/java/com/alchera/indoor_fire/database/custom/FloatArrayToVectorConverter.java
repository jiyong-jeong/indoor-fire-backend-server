package com.alchera.indoor_fire.database.custom;

import org.apache.commons.lang3.ArrayUtils;

import jakarta.persistence.AttributeConverter;

public class FloatArrayToVectorConverter implements AttributeConverter<Float[], float[]> {
  @Override
  public float[] convertToDatabaseColumn(Float[] attribute) {
    if (attribute == null) {
      return null;
    }
    return ArrayUtils.toPrimitive(attribute, 0.0f);
  }

  @Override
  public Float[] convertToEntityAttribute(float[] dbData) {
    if (dbData == null) {
      return null;
    }

    return ArrayUtils.toObject(dbData);
  }
}
