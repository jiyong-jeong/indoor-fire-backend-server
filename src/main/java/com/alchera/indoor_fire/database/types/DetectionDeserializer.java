package com.alchera.indoor_fire.database.types;

import com.fasterxml.jackson.core.JsonParser;
import com.fasterxml.jackson.databind.DeserializationContext;
import com.fasterxml.jackson.databind.JsonDeserializer;
import com.fasterxml.jackson.databind.JsonNode;
import java.io.IOException;

public class DetectionDeserializer extends JsonDeserializer<Detection> {

  @Override
  public Detection deserialize(JsonParser p, DeserializationContext ctxt) throws IOException {
    JsonNode node = p.getCodec().readTree(p);
    Detection detection = new Detection();

    // confidence 설정
    if (node.has("confidence")) {
      detection.setConfidence(node.get("confidence").floatValue());
    }

    // class_name -> label 매핑
    if (node.has("class_name")) {
      String className = node.get("class_name").asText();
      detection.setLabel(className);
    }

    // class_id 설정
    if (node.has("class_id")) {
      detection.setClassId(node.get("class_id").intValue());
    }

    // bbox 처리: (x, y, width, height) -> (x1, y1, x2, y2)
    if (node.has("bbox") && node.get("bbox").isArray()) {
      JsonNode bboxNode = node.get("bbox");
      if (bboxNode.size() >= 4) {
        float x = bboxNode.get(0).floatValue();
        float y = bboxNode.get(1).floatValue();
        float width = bboxNode.get(2).floatValue();
        float height = bboxNode.get(3).floatValue();

        detection.setX1(x);
        detection.setY1(y);
        detection.setX2(x + width);
        detection.setY2(y + height);
        detection.setArea(width * height);
      }
    }

    // 직접 x1, y1, x2, y2 필드가 있는 경우도 처리
    if (node.has("x1"))
      detection.setX1(node.get("x1").floatValue());
    if (node.has("y1"))
      detection.setY1(node.get("y1").floatValue());
    if (node.has("x2"))
      detection.setX2(node.get("x2").floatValue());
    if (node.has("y2"))
      detection.setY2(node.get("y2").floatValue());
    if (node.has("area"))
      detection.setArea(node.get("area").floatValue());
    if (node.has("label"))
      detection.setLabel(node.get("label").asText());

    return detection;
  }
}