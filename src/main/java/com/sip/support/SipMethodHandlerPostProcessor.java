package com.sip.support;

import com.sip.annotation.SipHandler;
import com.sip.annotation.SipMethod;
import com.sip.core.SIPRequest;
import com.sip.event.SipRequestEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.BeansException;
import org.springframework.beans.factory.config.BeanPostProcessor;
import org.springframework.context.ApplicationContext;
import org.springframework.context.ApplicationContextAware;
import org.springframework.context.ApplicationListener;
import org.springframework.stereotype.Component;

import java.lang.reflect.Method;
import java.net.InetSocketAddress;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * SIP 方法处理器后处理器
 * <p>
 * 扫描并注册带有 @SipMethod 注解的处理方法
 * </p>
 */
@Component
public class SipMethodHandlerPostProcessor implements BeanPostProcessor, ApplicationContextAware, ApplicationListener<SipRequestEvent> {
    
    private static final Logger logger = LoggerFactory.getLogger(SipMethodHandlerPostProcessor.class);
    
    private ApplicationContext applicationContext;
    private final Map<String, List<MethodHandler>> handlers = new ConcurrentHashMap<>();
    
    @Override
    public void setApplicationContext(ApplicationContext applicationContext) throws BeansException {
        this.applicationContext = applicationContext;
    }
    
    @Override
    public Object postProcessAfterInitialization(Object bean, String beanName) throws BeansException {
        Class<?> clazz = bean.getClass();
        
        // 检查是否有 @SipHandler 注解或者有 @SipMethod 方法
        boolean isSipHandler = clazz.isAnnotationPresent(SipHandler.class);
        
        for (Method method : clazz.getDeclaredMethods()) {
            SipMethod sipMethod = method.getAnnotation(SipMethod.class);
            if (sipMethod != null) {
                String sipMethodName = sipMethod.value().toUpperCase();
                
                handlers.computeIfAbsent(sipMethodName, k -> new ArrayList<>())
                    .add(new MethodHandler(bean, method));
                
                logger.info("Registered SIP {} handler: {}.{}", 
                    sipMethodName, clazz.getSimpleName(), method.getName());
            }
        }
        
        return bean;
    }
    
    @Override
    public void onApplicationEvent(SipRequestEvent event) {
        String method = event.getMethod();
        List<MethodHandler> methodHandlers = handlers.get(method);
        
        if (methodHandlers != null && !methodHandlers.isEmpty()) {
            for (MethodHandler handler : methodHandlers) {
                try {
                    handler.invoke(event.getRequest(), event.getRemoteAddress(), event.getTransport());
                } catch (Exception e) {
                    logger.error("Error invoking SIP method handler", e);
                }
            }
        }
    }
    
    /**
     * 方法处理器
     */
    private static class MethodHandler {
        private final Object bean;
        private final Method method;
        
        public MethodHandler(Object bean, Method method) {
            this.bean = bean;
            this.method = method;
            this.method.setAccessible(true);
        }
        
        public void invoke(SIPRequest request, InetSocketAddress remoteAddress, String transport) throws Exception {
            Class<?>[] paramTypes = method.getParameterTypes();
            Object[] args = new Object[paramTypes.length];
            
            for (int i = 0; i < paramTypes.length; i++) {
                if (SIPRequest.class.isAssignableFrom(paramTypes[i])) {
                    args[i] = request;
                } else if (InetSocketAddress.class.isAssignableFrom(paramTypes[i])) {
                    args[i] = remoteAddress;
                } else if (String.class.isAssignableFrom(paramTypes[i])) {
                    args[i] = transport;
                }
            }
            
            method.invoke(bean, args);
        }
    }
}
