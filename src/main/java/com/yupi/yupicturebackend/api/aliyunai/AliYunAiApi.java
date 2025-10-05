package com.yupi.yupicturebackend.api.aliyunai;

import cn.hutool.core.util.StrUtil;
import cn.hutool.http.ContentType;
import cn.hutool.http.Header;
import cn.hutool.http.HttpRequest;
import cn.hutool.http.HttpResponse;
import cn.hutool.json.JSONUtil;
import com.yupi.yupicturebackend.api.aliyunai.model.CreateOutPaintingTaskRequest;
import com.yupi.yupicturebackend.api.aliyunai.model.CreateOutPaintingTaskResponse;
import com.yupi.yupicturebackend.api.aliyunai.model.GetOutPaintingTaskResponse;
import com.yupi.yupicturebackend.exception.BusinessException;
import com.yupi.yupicturebackend.exception.ErrorCode;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

@Slf4j
@Component
public class AliYunAiApi {

    //读取配置文件
    @Value("${aliYunAi.apiKey}")
    private String apiKey;


    //创建任务
    public static final String CREATE_OUT_PAINTING_TASK_URL = "https://dashscope.aliyuncs.com/api/v1/services/aigc/image2image/out-painting";

    //查询任务状态
    public static final String GET_OUT_PAINTING_TASK_URL = "https://dashscope.aliyuncs.com/api/v1/tasks/%s";

    //创建任务
    public CreateOutPaintingTaskResponse createOutPaintingTask(CreateOutPaintingTaskRequest createOutPaintingTaskRequest) {
        if(createOutPaintingTaskRequest == null){
            throw new BusinessException(ErrorCode.OPERATION_ERROR,"扩图参数为空");
        }
        //发送请求
        //curl --location --request POST 'https://dashscope.aliyuncs.com/api/v1/services/aigc/image2image/out-painting' \
        //--header 'X-DashScope-Async: enable' \
        //--header "Authorization: Bearer $DASHSCOPE_API_KEY" \
        //--header 'Content-Type: application/json' \
        //--data '{
        //    "model": "image-out-painting",
        //    "input": {
        //        "image_url": "https://huarong123.oss-cn-hangzhou.aliyuncs.com/image/%E5%9B%BE%E5%83%8F%E7%94%BB%E9%9D%A2%E6%89%A9%E5%B1%95.png"
        //    },
        //    "parameters": {
        //        "angle": 90,
        //        "x_scale": 1.5,
        //        "y_scale": 1.5
        //    }
        //}'
        HttpRequest httpRequest = HttpRequest.post(CREATE_OUT_PAINTING_TASK_URL)
                .header(Header.AUTHORIZATION, "Bearer " + apiKey)
                // 必须开启异步处理，设置为enable。
                .header("X-DashScope-Async", "enable")
                .header(Header.CONTENT_TYPE, ContentType.JSON.getValue())
                .body(JSONUtil.toJsonStr(createOutPaintingTaskRequest));

        //处理相应
        try(HttpResponse httpResponse = httpRequest.execute()){
            if(!httpResponse.isOk()){
                throw new BusinessException(ErrorCode.OPERATION_ERROR,"AI扩图失败");
            }
            CreateOutPaintingTaskResponse response = JSONUtil.toBean(httpResponse.body(), CreateOutPaintingTaskResponse.class);
            if(response.getCode() != null){
                String errorMessage = response.getMessage();
                log.error("请求异常：{}",errorMessage);
                throw new BusinessException(ErrorCode.OPERATION_ERROR,"AI扩图失败" + errorMessage);
            }
            return response;
        }
    }
    //查询创建的任务结果
    public GetOutPaintingTaskResponse getOutPaintingTask(String taskId) {
        if(StrUtil.isBlank(taskId)){
            throw new BusinessException(ErrorCode.OPERATION_ERROR,"任务ID，不能为空");
        }
        //处理相应
        String url = String.format(GET_OUT_PAINTING_TASK_URL, taskId);
        try(HttpResponse httpResponse = HttpRequest.get(url)
                .header("Authorization","Bearer" + apiKey)
                .execute()
        ){
            if(!httpResponse.isOk()){
                throw new BusinessException(ErrorCode.OPERATION_ERROR,"获取任务结果失败");
            }
            return JSONUtil.toBean(httpResponse.body(), GetOutPaintingTaskResponse.class);
        }
    }
}
