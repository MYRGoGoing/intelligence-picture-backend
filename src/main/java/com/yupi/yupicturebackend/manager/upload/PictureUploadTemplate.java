package com.yupi.yupicturebackend.manager.upload;


import cn.hutool.core.collection.CollUtil;
import cn.hutool.core.date.DateUtil;
import cn.hutool.core.io.FileUtil;
import cn.hutool.core.util.NumberUtil;
import cn.hutool.core.util.RandomUtil;
import cn.hutool.core.util.StrUtil;
import cn.hutool.http.HttpResponse;
import cn.hutool.http.HttpStatus;
import cn.hutool.http.HttpUtil;
import cn.hutool.http.Method;
import com.qcloud.cos.model.PutObjectResult;
import com.qcloud.cos.model.ciModel.persistence.CIObject;
import com.qcloud.cos.model.ciModel.persistence.ImageInfo;
import com.qcloud.cos.model.ciModel.persistence.ProcessResults;
import com.yupi.yupicturebackend.config.CosClientConfig;
import com.yupi.yupicturebackend.exception.BusinessException;
import com.yupi.yupicturebackend.exception.ErrorCode;
import com.yupi.yupicturebackend.exception.ThrowUtils;
import com.yupi.yupicturebackend.manager.CosManager;
import com.yupi.yupicturebackend.model.dto.file.UploadPictureResult;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import javax.annotation.Resource;
import java.io.File;
import java.net.MalformedURLException;
import java.net.URL;
import java.util.Arrays;
import java.util.Date;
import java.util.List;

@Slf4j
@Service
public abstract class PictureUploadTemplate {
    @Resource
    private CosClientConfig cosClientConfig;

    @Resource
    private CosManager cosManager;

    public UploadPictureResult uploadPicture(Object inputSource,String uploadPathPrefix) {
        //1校验图片
        validPicture(inputSource);
        //2图片上传地址
        String uuid = RandomUtil.randomString(16);
        String originalFilename = getOriginalFilename(inputSource);
        //3自己拼接文件上传路径，而不是使用原始文件名称，可以增强安全性
        String uploadFilename = String.format("%s_%s.%s", DateUtil.formatDate(new Date()),uuid,FileUtil.getSuffix(originalFilename));
        String uploadPath = String.format("/%s/%s",uploadPathPrefix,uploadFilename);
        //解析结果并且返回
        File file = null;
        try {
            //3创建临时文件 获取文件到服务器
            file =  File.createTempFile(uploadPath, null);
            //处理文件来源
            processFile(inputSource,file);
            //4上传图片到对象存储
            PutObjectResult putObjectResult = cosManager.putPictureObject(uploadPath, file);
            //5.获取图片信息对象
            ImageInfo imageInfo = putObjectResult.getCiUploadResult().getOriginalInfo().getImageInfo();
            //获取图片处理结果
            ProcessResults processResults = putObjectResult.getCiUploadResult().getProcessResults();
            List<CIObject> objectList = processResults.getObjectList();
            if(CollUtil.isNotEmpty(objectList)){
                //获取压缩之后得到的文件信息
                CIObject compressCiObject = objectList.get(0);
                //缩略图默认等于压缩图 如果列表里没有图片的话
                CIObject thumbnailCiObject = compressCiObject;
                if(objectList.size()>1){
                   thumbnailCiObject = objectList.get(1);
                }
                //封装压缩图的返回结果
                return buildResult(originalFilename,compressCiObject,thumbnailCiObject,imageInfo);

            }
            return buildResult(imageInfo, uploadPath, originalFilename, file);
        } catch (Exception e) {
            log.error("图片上传到对象存储失败 " + e);
            throw new BusinessException(ErrorCode.SYSTEM_ERROR,"上传失败");
        }finally {
            this.deleteTempFile(file);
        }

        //临时文件清理


    }

    /**
     * 封装压缩图片的返回结果
     * @param originalFilename
     * @param compressCiObject 压缩后的对象
     * @oaram thumbnailCiObject 缩略图对象
     * @return
     */
    private UploadPictureResult buildResult(String originalFilename, CIObject compressCiObject, CIObject thumbnailCiObject,ImageInfo imageInfo) {
        //计算宽高
        int picWidth = compressCiObject.getWidth();
        int picHeight = compressCiObject.getHeight();
        double picScale = NumberUtil.round(picWidth*1.0/picHeight,2).doubleValue();
        //封装可访问的地址
        UploadPictureResult uploadPictureResult = new UploadPictureResult();
        uploadPictureResult.setUrl(cosClientConfig.getHost()+"/"+ compressCiObject.getKey());
        uploadPictureResult.setPicName(FileUtil.getSuffix(originalFilename));
        uploadPictureResult.setPicSize(compressCiObject.getSize().longValue());
        uploadPictureResult.setPicWidth(picWidth);
        uploadPictureResult.setPicHeight(picHeight);
        uploadPictureResult.setPicScale(picScale);
        uploadPictureResult.setPicFormat(compressCiObject.getFormat());
        uploadPictureResult.setPicColor(imageInfo.getAve());

        //设置缩略图地址
        uploadPictureResult.setThumbnailUrl(cosClientConfig.getHost()+"/"+ thumbnailCiObject.getKey());
        //返回可访问的地址
        return uploadPictureResult;


    }


    /**
     * 校验输入源
     * @param inputSource
     */
    protected abstract void validPicture(Object inputSource) ;
    protected abstract String getOriginalFilename(Object inputSource);
    protected abstract void processFile(Object inputSource,File file) throws Exception;





    /**
     * 封装返回结果
     * @param imageInfo 对象存储图片返回信息
     * @param uploadPath
     * @param originalFilename
     * @param file
     * @return
     */
    private UploadPictureResult buildResult(ImageInfo imageInfo, String uploadPath, String originalFilename, File file) {
        //计算宽高
        int picWidth = imageInfo.getWidth();
        int picHeight = imageInfo.getHeight();
        double picScale = NumberUtil.round(picWidth*1.0/picHeight,2).doubleValue();
        //封装可访问的地址
        UploadPictureResult uploadPictureResult = new UploadPictureResult();
        uploadPictureResult.setUrl(cosClientConfig.getHost()+"/"+ uploadPath);
        uploadPictureResult.setPicName(FileUtil.getSuffix(originalFilename));
        uploadPictureResult.setPicSize(FileUtil.size(file));
        uploadPictureResult.setPicWidth(picWidth);
        uploadPictureResult.setPicHeight(picHeight);
        uploadPictureResult.setPicScale(picScale);
        uploadPictureResult.setPicFormat(imageInfo.getFormat());
        uploadPictureResult.setPicColor(imageInfo.getAve());
        //返回可访问的地址
        return uploadPictureResult;
    }
    /**
     * 清理临时文件
     * @param file
     */
    public static void deleteTempFile(File file) {
        if(file != null){
            //删除临时文件
            boolean deleteResult = file.delete();
            if(!deleteResult){
                log.error("file delete error, filepath = {} ", file.getAbsolutePath());
            }
        }
    }

    }
// 对象存储 =》 后端 保存文件 =》 前端
// 对象存储 =》 后端 流 =》 前端
//主流 前端 加 一个 临时的key  然后 =》