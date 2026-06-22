/**
 * 风控配置页面
 */
import { useState, useEffect } from 'react';
import { Card, Form, InputNumber, Button, message, Divider, Space, Tag } from 'antd';
import { SaveOutlined, ReloadOutlined } from '@ant-design/icons';
import { riskControlApi } from '@/api/riskControl';
import type { RiskControl } from '@/types/riskControl';

export const RiskControlPage = () => {
  const [form] = Form.useForm();
  const [loading, setLoading] = useState(false);
  const [saving, setSaving] = useState(false);
  const [config, setConfig] = useState<RiskControl | null>(null);

  const fetchConfig = async () => {
    setLoading(true);
    try {
      const response = await riskControlApi.get();
      setConfig(response);
      form.setFieldsValue(response);
    } catch (error) {
      message.error('获取配置失败');
    } finally {
      setLoading(false);
    }
  };

  const handleSubmit = async () => {
    try {
      const values = await form.validateFields();
      setSaving(true);
      
      await riskControlApi.update({
        device_id: null, // 默认配置
        ...values,
      });
      
      message.success('保存成功');
      fetchConfig();
    } catch (error) {
      console.error('保存失败:', error);
    } finally {
      setSaving(false);
    }
  };

  const handleReset = () => {
    if (config) {
      form.setFieldsValue(config);
      message.info('已重置为当前配置');
    }
  };

  useEffect(() => {
    fetchConfig();
  }, []);

  return (
    <div style={{ maxWidth: 800 }}>
      <Card
        title="风控参数配置"
        extra={
          <Space>
            <Tag color="blue">默认配置</Tag>
            <Button icon={<ReloadOutlined />} onClick={fetchConfig} loading={loading}>
              刷新
            </Button>
          </Space>
        }
        loading={loading}
      >
        <Form
          form={form}
          layout="vertical"
          onFinish={handleSubmit}
        >
          <Divider orientation="left">操作频率控制</Divider>
          
          <Form.Item
            name="max_comments_per_day"
            label="每次评论上限"
            rules={[{ required: true, message: '请输入每次评论上限' }]}
          >
            <InputNumber
              min={1}
              max={100}
              style={{ width: '100%' }}
              addonAfter="条"
            />
          </Form.Item>

          <Form.Item
            name="max_dm_per_day"
            label="每次私信上限"
            rules={[{ required: true, message: '请输入每次私信上限' }]}
            extra="单次抖音自动化运行中，最多向多少个用户发送私信"
          >
            <InputNumber
              min={1}
              max={100}
              style={{ width: '100%' }}
              addonAfter="条"
            />
          </Form.Item>

          <Space style={{ width: '100%' }} size="large">
            <Form.Item
              name="comment_interval_min"
              label="评论最小间隔"
              rules={[{ required: true, message: '请输入最小间隔' }]}
              style={{ flex: 1 }}
            >
              <InputNumber
                min={1}
                style={{ width: '100%' }}
                addonAfter="秒"
              />
            </Form.Item>

            <Form.Item
              name="comment_interval_max"
              label="评论最大间隔"
              rules={[{ required: true, message: '请输入最大间隔' }]}
              style={{ flex: 1 }}
            >
              <InputNumber
                min={1}
                style={{ width: '100%' }}
                addonAfter="秒"
              />
            </Form.Item>
          </Space>

          <Space style={{ width: '100%' }} size="large">
            <Form.Item
              name="dm_interval_min"
              label="私信最小间隔"
              rules={[{ required: true, message: '请输入最小间隔' }]}
              style={{ flex: 1 }}
            >
              <InputNumber
                min={1}
                style={{ width: '100%' }}
                addonAfter="秒"
              />
            </Form.Item>

            <Form.Item
              name="dm_interval_max"
              label="私信最大间隔"
              rules={[{ required: true, message: '请输入最大间隔' }]}
              style={{ flex: 1 }}
            >
              <InputNumber
                min={1}
                style={{ width: '100%' }}
                addonAfter="秒"
              />
            </Form.Item>
          </Space>

          <Divider orientation="left">随机化参数</Divider>

          <Form.Item
            name="click_offset_range"
            label="点击偏移范围"
            rules={[{ required: true, message: '请输入点击偏移范围' }]}
            extra="点击位置的随机偏移量，建议：5-20 像素"
          >
            <InputNumber
              min={0}
              max={50}
              style={{ width: '100%' }}
              addonBefore="±"
              addonAfter="像素"
            />
          </Form.Item>

          <Space style={{ width: '100%' }} size="large">
            <Form.Item
              name="delay_range_min"
              label="延迟最小值"
              rules={[{ required: true, message: '请输入最小延迟' }]}
              style={{ flex: 1 }}
            >
              <InputNumber
                min={0}
                style={{ width: '100%' }}
                addonAfter="毫秒"
              />
            </Form.Item>

            <Form.Item
              name="delay_range_max"
              label="延迟最大值"
              rules={[{ required: true, message: '请输入最大延迟' }]}
              style={{ flex: 1 }}
            >
              <InputNumber
                min={0}
                style={{ width: '100%' }}
                addonAfter="毫秒"
              />
            </Form.Item>
          </Space>

          <Form.Item style={{ marginTop: 24 }}>
            <Space>
              <Button
                type="primary"
                htmlType="submit"
                icon={<SaveOutlined />}
                loading={saving}
              >
                保存配置
              </Button>
              <Button onClick={handleReset}>
                重置
              </Button>
            </Space>
          </Form.Item>
        </Form>
      </Card>
    </div>
  );
};
