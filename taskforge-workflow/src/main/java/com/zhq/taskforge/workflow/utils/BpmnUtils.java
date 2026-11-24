package com.zhq.taskforge.workflow.utils;

import java.io.StringReader;

import javax.xml.stream.XMLInputFactory;
import javax.xml.stream.XMLStreamException;
import javax.xml.stream.XMLStreamReader;

import org.flowable.bpmn.converter.BpmnXMLConverter;
import org.flowable.bpmn.exceptions.XMLException;
import org.flowable.bpmn.model.BpmnModel;
import org.springframework.util.StringUtils;

import com.zhq.taskforge.common.exception.ServiceException;

/**
 * BPMN XML 解析。
 * <p>
 * 关掉 DTD / 外部实体，防止导入接口被 XXE 攻击。
 */

//类的作用：将前端的BPMN xml 字符串，转成java中的 BpmnModel对象
//1. 转换采用BpmnXMLConverter方法来进行转换。
//2.转换的时候要关闭DTO /外部实体，防止xxe注入风险。
public final class BpmnUtils {

    private BpmnUtils() {
    }

    public static BpmnModel parse(String bpmnXml) {
        if (!StringUtils.hasText(bpmnXml)) {
            throw new ServiceException("BPMN XML 不能为空");
        }
        try {
            XMLInputFactory factory = XMLInputFactory.newInstance();
            factory.setProperty(XMLInputFactory.SUPPORT_DTD, false);
            factory.setProperty(XMLInputFactory.IS_SUPPORTING_EXTERNAL_ENTITIES, false);
            XMLStreamReader reader = factory.createXMLStreamReader(new StringReader(bpmnXml));
            BpmnModel bpmnModel = new BpmnXMLConverter().convertToBpmnModel(reader);
            if (bpmnModel.getMainProcess() == null) {
                throw new ServiceException("BPMN 里没有 process 节点");
            }
            return bpmnModel;
        } catch (XMLStreamException | XMLException e) {
            throw new ServiceException("BPMN XML 解析失败：" + e.getMessage());
        }
    }
}
