package io.github.nahushkashyap.ocr.recognition;

import java.util.List;

public interface CharacterNormaliser {

    double normaliseX(double pageX);

    double normaliseY(double pageY);

    String getName();
}

// Position carries case: 'o' sits between 0 and 1, 'O' past 1, 'p' below 0.
class BaselineNormaliser implements CharacterNormaliser {

    private double centreX;
    private double baselineY;
    private double xHeight;

    public BaselineNormaliser(double centreX, double baselineY, double xHeight) {
        this.centreX = centreX;
        this.baselineY = baselineY;
        this.xHeight = xHeight <= 0 ? 1 : xHeight;
    }

    @Override
    public double normaliseX(double pageX) {
        return (pageX - centreX) / xHeight;
    }

    @Override
    public double normaliseY(double pageY) {
        return (baselineY - pageY) / xHeight;
    }

    @Override
    public String getName() {
        return "baseline/x-height";
    }
}

class MomentNormaliser implements CharacterNormaliser {

    private double centroidX;
    private double centroidY;
    private double scale;

    private MomentNormaliser(double centroidX, double centroidY, double scale) {
        this.centroidX = centroidX;
        this.centroidY = centroidY;
        this.scale = scale <= 0 ? 1 : scale;
    }

    public static MomentNormaliser of(List<Outline.Vertex> vertices) {
        double totalX = 0;
        double totalY = 0;
        for (Outline.Vertex vertex : vertices) {
            totalX += vertex.x();
            totalY += vertex.y();
        }
        double centreX = vertices.isEmpty() ? 0 : totalX / vertices.size();
        double centreY = vertices.isEmpty() ? 0 : totalY / vertices.size();

        double secondMoment = 0;
        for (Outline.Vertex vertex : vertices) {
            double dx = vertex.x() - centreX;
            double dy = vertex.y() - centreY;
            secondMoment += dx * dx + dy * dy;
        }
        double spread = vertices.isEmpty() ? 1 : Math.sqrt(secondMoment / vertices.size());
        return new MomentNormaliser(centreX, centreY, spread);
    }

    @Override
    public double normaliseX(double pageX) {
        return (pageX - centroidX) / scale;
    }

    @Override
    public double normaliseY(double pageY) {
        return (centroidY - pageY) / scale;
    }

    @Override
    public String getName() {
        return "moment";
    }
}
