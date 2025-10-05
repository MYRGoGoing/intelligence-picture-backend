package com.yupi.yupicturebackend.utils;

public class ColorTransformUtils {
    private ColorTransformUtils(){

    }

    /**
     * 获取标准颜色  （将数据万象的 5 位 转换为 6位）
     * @param color
     * @return
     */
    public static String getStandardColor(String color){
        //每一种 rgb色值 都有可能只有一个0 要转换为 00
        //如果是五位  不用转换  如果是五位  要给第四位加个 0
        //0x080e0 => 0x080e00
        if(color.length() == 7){
            color = color.substring(0,4)+ "0" + color.substring(4,7);

        }
        return color;

    }
}
