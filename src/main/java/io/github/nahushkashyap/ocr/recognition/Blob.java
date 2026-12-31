package io.github.nahushkashyap.ocr.recognition;

import io.github.nahushkashyap.ocr.model.OcrImage;

import java.util.ArrayList;
import java.util.List;

public class Blob {

    private int x;
    private int y;
    private int width;
    private int height;
    private boolean[] mask;
    private List<Outline> outlines;

    public Blob(int x, int y, int width, int height, boolean[] mask) {
        this.x = x;
        this.y = y;
        this.width = width;
        this.height = height;
        this.mask = mask;
        this.outlines = Outline.trace(mask, width, height);
    }

    public int getX() {
        return x;
    }

    public int getY() {
        return y;
    }

    public int getWidth() {
        return width;
    }

    public int getHeight() {
        return height;
    }

    public int getRight() {
        return x + width;
    }

    public int getBottom() {
        return y + height;
    }

    public int getCentreX() {
        return x + width / 2;
    }

    public boolean[] getMask() {
        return mask;
    }

    public List<Outline> getOutlines() {
        return outlines;
    }

    public int getInkCount() {
        int ink = 0;
        for (boolean pixel : mask) {
            if (pixel) {
                ink++;
            }
        }
        return ink;
    }

    public static Blob merge(List<Blob> parts) {
        int left = Integer.MAX_VALUE;
        int top = Integer.MAX_VALUE;
        int right = Integer.MIN_VALUE;
        int bottom = Integer.MIN_VALUE;
        for (Blob part : parts) {
            left = Math.min(left, part.getX());
            top = Math.min(top, part.getY());
            right = Math.max(right, part.getRight());
            bottom = Math.max(bottom, part.getBottom());
        }

        int mergedWidth = right - left;
        int mergedHeight = bottom - top;
        boolean[] merged = new boolean[mergedWidth * mergedHeight];
        for (Blob part : parts) {
            for (int py = 0; py < part.getHeight(); py++) {
                for (int px = 0; px < part.getWidth(); px++) {
                    if (part.getMask()[py * part.getWidth() + px]) {
                        int tx = part.getX() - left + px;
                        int ty = part.getY() - top + py;
                        merged[ty * mergedWidth + tx] = true;
                    }
                }
            }
        }
        return new Blob(left, top, mergedWidth, mergedHeight, merged);
    }

    public static List<Blob> single(Blob blob) {
        List<Blob> one = new ArrayList<>();
        one.add(blob);
        return one;
    }

    private static final int MINIMUM_AREA = 2;

    // 8-connectivity, or a thin diagonal stroke is found as separate dots.
    private static final int[] NEIGHBOUR_DX = {-1, 0, 1, -1, 1, -1, 0, 1};
    private static final int[] NEIGHBOUR_DY = {-1, -1, -1, 0, 0, 1, 1, 1};

    public static List<Blob> find(OcrImage image) {
        int width = image.getWidth();
        int height = image.getHeight();
        boolean[] ink = new boolean[width * height];
        for (int y = 0; y < height; y++) {
            for (int x = 0; x < width; x++) {
                ink[y * width + x] = image.isForeground(x, y);
            }
        }
        return findInMask(ink, width, height, 0, 0);
    }

    public static List<Blob> findInMask(
            boolean[] ink, int width, int height, int originX, int originY) {
        boolean[] visited = new boolean[ink.length];
        int[] stack = new int[ink.length]; // explicit; recursion overflows on a full page
        List<Blob> blobs = new ArrayList<>();

        for (int startY = 0; startY < height; startY++) {
            for (int startX = 0; startX < width; startX++) {
                int startIndex = startY * width + startX;
                if (visited[startIndex] || !ink[startIndex]) {
                    continue;
                }

                int size = 0;
                stack[size++] = startIndex;
                visited[startIndex] = true;

                int minX = startX;
                int maxX = startX;
                int minY = startY;
                int maxY = startY;
                List<Integer> pixels = new ArrayList<>();

                while (size > 0) {
                    int index = stack[--size];
                    int px = index % width;
                    int py = index / width;
                    pixels.add(index);

                    minX = Math.min(minX, px);
                    maxX = Math.max(maxX, px);
                    minY = Math.min(minY, py);
                    maxY = Math.max(maxY, py);

                    for (int n = 0; n < NEIGHBOUR_DX.length; n++) {
                        int nx = px + NEIGHBOUR_DX[n];
                        int ny = py + NEIGHBOUR_DY[n];
                        if (nx < 0 || ny < 0 || nx >= width || ny >= height) {
                            continue;
                        }
                        int neighbour = ny * width + nx;
                        if (!visited[neighbour] && ink[neighbour]) {
                            visited[neighbour] = true;
                            stack[size++] = neighbour;
                        }
                    }
                }

                if (pixels.size() < MINIMUM_AREA) {
                    continue;
                }

                int blobWidth = maxX - minX + 1;
                int blobHeight = maxY - minY + 1;
                boolean[] mask = new boolean[blobWidth * blobHeight];
                for (int index : pixels) {
                    mask[(index / width - minY) * blobWidth + (index % width - minX)] = true;
                }
                blobs.add(new Blob(originX + minX, originY + minY, blobWidth, blobHeight, mask));
            }
        }
        return blobs;
    }
}
