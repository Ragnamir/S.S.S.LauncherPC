package com.shcherbstuff.fwcontrolapp.service;

/**
 * Утилита для работы с масками каналов.
 */
public final class ChannelMaskUtils {

    private ChannelMaskUtils() {
    }

    /**
     * Преобразует индекс канала в маску каналов для пускалки.
     * 
     * @param channelIndex индекс канала (0..bankDepth*8-1)
     * @param bankDepth глубина банка (количество байтов в маске)
     * @return маска каналов, где установлен бит для указанного канала
     */
    public static byte[] createMaskForChannel(int channelIndex, int bankDepth) {
        if (channelIndex < 0 || channelIndex >= bankDepth * 8) {
            throw new IllegalArgumentException(
                    String.format("channelIndex %d выходит за пределы [0, %d)", channelIndex, bankDepth * 8));
        }
        
        byte[] mask = new byte[bankDepth];
        int bankIndex = channelIndex / 8;
        int bitIndex = channelIndex % 8;
        mask[bankIndex] = (byte) (1 << bitIndex);
        return mask;
    }

    /**
     * Добавляет канал к существующей маске.
     * 
     * @param existingMask существующая маска каналов
     * @param channelIndex индекс канала для добавления
     * @return новая маска с добавленным каналом
     */
    public static byte[] addChannelToMask(byte[] existingMask, int channelIndex) {
        if (existingMask == null || existingMask.length == 0) {
            throw new IllegalArgumentException("Маска не может быть null или пустой");
        }
        
        int bankDepth = existingMask.length;
        if (channelIndex < 0 || channelIndex >= bankDepth * 8) {
            throw new IllegalArgumentException(
                    String.format("channelIndex %d выходит за пределы [0, %d)", channelIndex, bankDepth * 8));
        }
        
        byte[] newMask = existingMask.clone();
        int bankIndex = channelIndex / 8;
        int bitIndex = channelIndex % 8;
        newMask[bankIndex] |= (byte) (1 << bitIndex);
        return newMask;
    }
}




